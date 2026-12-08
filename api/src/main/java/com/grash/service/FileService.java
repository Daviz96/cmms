package com.grash.service;

import com.grash.advancedsearch.FilterField;
import com.grash.advancedsearch.SearchCriteria;
import com.grash.advancedsearch.SpecificationBuilder;
import com.grash.dto.FilePatchDTO;
import com.grash.dto.filelibrary.FileAssociationRequestDTO;
import com.grash.dto.filelibrary.FileUploadMetadata;
import com.grash.dto.license.LicenseEntitlement;
import com.grash.exception.CustomException;
import com.grash.factory.StorageServiceFactory;
import com.grash.model.DocumentCategory;
import com.grash.model.File;
import com.grash.model.RequestPortal;
import com.grash.model.Task;
import com.grash.model.User;
import com.grash.model.enums.*;
import com.grash.repository.FileRepository;
import com.grash.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileService {
    private final FileRepository fileRepository;
    private final StorageServiceFactory storageServiceFactory;
    private final TaskRepository taskRepository;
    private final LicenseService licenseService;
    private final RequestPortalService requestPortalService;
    private final RateLimiterService rateLimiterService;
    private final FileLibraryService fileLibraryService;
    private final DocumentCategoryService documentCategoryService;
    private final RecaptchaService recaptchaService;

    public File create(File file) {
        return fileRepository.save(file);
    }

    public File update(File file) {
        return fileRepository.save(file);
    }

    public Collection<File> getAll() {
        return fileRepository.findAll();
    }

    public void delete(Long id) {
        // MOD-004B — remove the storage object(s) before deleting the metadata so binaries are not
        // orphaned. Authorization and tenant isolation are enforced upstream (FileController's
        // canBeDeletedBy) and by CompanyAudit @PostLoad when the entity is loaded here; this method
        // does not bypass either.
        fileRepository.findById(id).ifPresent(file -> {
            deleteStorageObjectQuietly(file.getPath());
            deleteStorageObjectQuietly(file.getThumbnailPath());
        });
        fileRepository.deleteById(id);
    }

    private void deleteStorageObjectQuietly(String path) {
        if (path == null || path.isBlank()) return;
        try {
            storageServiceFactory.getStorageService().delete(path);
        } catch (Exception e) {
            // Best-effort: never block metadata deletion because the binary could not be removed.
            log.warn("Failed to delete storage object '{}' while deleting file metadata", path, e);
        }
    }

    public Optional<File> findById(Long id) {
        return fileRepository.findById(id);
    }

    public Collection<File> findByCompany(Long id) {
        return fileRepository.findByCompany_Id(id);
    }

    public Page<File> findBySearchCriteria(SearchCriteria searchCriteria) {
        SpecificationBuilder<File> builder = new SpecificationBuilder<>();
        searchCriteria.getFilterFields().forEach(builder::with);
        Pageable page = PageRequest.of(searchCriteria.getPageNum(), searchCriteria.getPageSize(),
                searchCriteria.getDirection(), searchCriteria.getSortField());
        return fileRepository.findAll(builder.build(), page);
    }

    @Transactional
    public Collection<File> uploadFiles(MultipartFile[] filesReq, String hidden, FileType fileType,
                                        Boolean bypass, Integer taskId, User user) {
        return uploadFiles(filesReq, hidden, fileType, bypass, taskId, null, user);
    }

    /**
     * Upload, optionally with document-center metadata and links (study §20/§23). Order:
     * <ol>
     *     <li>gates (licence, rate limit, permission) and full validation of metadata and links: an error
     *     here has no side effect;</li>
     *     <li>storage upload of every file;</li>
     *     <li>DB rows (file + links) in this transaction;</li>
     *     <li>on rollback the uploaded objects are removed from the storage (compensation).</li>
     * </ol>
     */
    @Transactional
    public Collection<File> uploadFiles(MultipartFile[] filesReq, String hidden, FileType fileType,
                                        Boolean bypass, Integer taskId, FileUploadMetadata metadata, User user) {
        if (!licenseService.hasEntitlement(LicenseEntitlement.FILE_ATTACHMENTS))
            throw new CustomException("You need a license to add a file", HttpStatus.FORBIDDEN);
        boolean isBypass = Boolean.TRUE.equals(bypass);
        if (!rateLimiterService.tryConsumeFileUpload(String.valueOf(user.getId()), isBypass)) {
            throw new CustomException("Rate limit exceeded. Try again later.", HttpStatus.TOO_MANY_REQUESTS);
        }
        if (isBypass || (user.getRole().getCreatePermissions().contains(PermissionEntity.FILES) &&
                user.getCompany().getSubscription().getSubscriptionPlan().getFeatures().contains(PlanFeatures.FILE))) {
            List<FileAssociationRequestDTO> links = metadata == null || metadata.getLinks().isEmpty()
                    ? List.of() : fileLibraryService.validateLinks(metadata.getLinks(), user);
            DocumentCategory category = metadata == null ? null
                    : documentCategoryService.getForCompany(metadata.getCategoryId(), user);
            Task task = null;
            if (taskId != null) {
                Optional<Task> optionalTask = taskRepository.findById(taskId.longValue());
                if (optionalTask.isPresent()) {
                    task = optionalTask.get();
                }
            }
            List<String> uploadedPaths = new ArrayList<>();
            registerStorageCompensation(uploadedPaths);
            Collection<File> result = new ArrayList<>();
            for (MultipartFile fileReq : filesReq) {
                String filePath = storageServiceFactory.getStorageService().upload(fileReq,
                        "company " + user.getCompany().getId());
                uploadedPaths.add(filePath);
                File file = new File(fileReq.getOriginalFilename(), filePath, fileType, task, "true".equals(hidden));
                if (metadata != null) {
                    file.setTitle(metadata.getTitle());
                    file.setDescription(metadata.getDescription());
                    file.setCategory(category);
                }
                File saved = links.isEmpty() ? create(file) : fileRepository.saveAndFlush(file);
                if (!links.isEmpty()) fileLibraryService.linkValidated(saved, links);
                result.add(saved);
            }
            return result;
        } else throw new CustomException("Access Denied", HttpStatus.FORBIDDEN);
    }

    /** Removes the objects uploaded by this transaction if it rolls back (best effort, logged). */
    private void registerStorageCompensation(List<String> uploadedPaths) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    uploadedPaths.forEach(FileService.this::deleteStorageObjectQuietly);
                }
            }
        });
    }

    @Transactional
    public Collection<File> uploadToRequestPortal(String uuid, MultipartFile[] filesReq,
                                                  FileType fileType, String clientIp, String recaptchaToken) {
        if (!rateLimiterService.resolveFileUploadBucket(clientIp).tryConsume(1)) {
            throw new CustomException("Rate limit exceeded. Try again later.", HttpStatus.TOO_MANY_REQUESTS);
        }
        // Public endpoint: the portal UUID is printed in the QR code. Same reCAPTCHA check as the
        // request creation, before anything reaches the storage (v1.6.1).
        recaptchaService.verify(recaptchaToken);

        RequestPortal requestPortal = requestPortalService.findByUuidByUser(uuid).orElseThrow(() -> new CustomException(
                "Request Portal not found", HttpStatus.NOT_FOUND));

        String folder = "company " + requestPortal.getCompany().getId() + "/request-portal/" + requestPortal.getUuid();

        Collection<File> result = new ArrayList<>();
        Arrays.asList(filesReq).forEach(fileReq -> {
            String filePath = storageServiceFactory.getStorageService().upload(fileReq, folder);
            File file = new File(fileReq.getOriginalFilename(), filePath, fileType, null, true);
            file.setCompany(requestPortal.getCompany());
            result.add(create(file));
        });
        return result;
    }

    public SearchCriteria getSearchCriteria(User user, SearchCriteria searchCriteria) {
        if (user.getRole().getRoleType().equals(RoleType.ROLE_CLIENT)) {
            if (user.getRole().getViewPermissions().contains(PermissionEntity.FILES)) {
                searchCriteria.filterCompany(user);
                boolean canViewOthers = user.getRole().getViewOtherPermissions().contains(PermissionEntity.FILES);
                if (!canViewOthers) {
                    searchCriteria.filterCreatedBy(user);
                }
                searchCriteria.getFilterFields().add(FilterField.builder()
                        .field("hidden")
                        .value(false)
                        .operation("eq")
                        .values(new ArrayList<>())
                        .alternatives(new ArrayList<>()).build());
            } else throw new CustomException("Access Denied", HttpStatus.FORBIDDEN);
        }
        return searchCriteria;
    }

    public File getById(Long id, User user) {
        Optional<File> optionalFile = fileRepository.findById(id);
        if (optionalFile.isPresent()) {
            File savedFile = optionalFile.get();
            if (savedFile.canBeViewedBy(user)) {
                return savedFile;
            } else throw new CustomException("Access denied", HttpStatus.FORBIDDEN);
        } else throw new CustomException("Not found", HttpStatus.NOT_FOUND);
    }

    @Transactional
    public File patchFile(Long id, FilePatchDTO file, User user) {
        Optional<File> optionalFile = fileRepository.findById(id);
        if (optionalFile.isPresent()) {
            File savedFile = optionalFile.get();
            if (savedFile.canBeEditedBy(user)) {
                String name = file.getName() == null ? "" : file.getName().trim();
                if (name.isEmpty()) throw new CustomException("File name is required", HttpStatus.BAD_REQUEST);
                // Renaming changes only the display/download name; the stored object keeps its path, and the
                // download appends the stored extension when the new name has none.
                savedFile.setName(name);
                // Document metadata: null = unchanged (older clients send only the name), "" = clear.
                if (file.getTitle() != null) savedFile.setTitle(blankToNull(file.getTitle()));
                if (file.getDescription() != null) savedFile.setDescription(blankToNull(file.getDescription()));
                if (file.getCategoryId() != null) {
                    savedFile.setCategory(file.getCategoryId().isEmpty() ? null
                            : documentCategoryService.getForCompany(file.getCategoryId().get(), user));
                }
                return update(savedFile);
            } else throw new CustomException("Forbidden", HttpStatus.FORBIDDEN);
        } else throw new CustomException("File not found", HttpStatus.NOT_FOUND);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Transactional
    public void deleteByIdAndUser(Long id, User user) {
        Optional<File> optionalFile = fileRepository.findById(id);
        if (optionalFile.isPresent()) {
            File savedFile = optionalFile.get();
            if (savedFile.canBeDeletedBy(user)) {
                delete(id);
            } else throw new CustomException("Forbidden", HttpStatus.FORBIDDEN);
        } else throw new CustomException("File not found", HttpStatus.NOT_FOUND);
    }
}
