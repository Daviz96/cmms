package com.grash.controller;


import com.grash.advancedsearch.SearchCriteria;
import com.grash.dto.FilePatchDTO;
import com.grash.dto.FileShowDTO;
import com.grash.dto.SuccessResponse;
import com.grash.dto.filelibrary.*;
import com.grash.exception.CustomException;
import com.grash.mapper.FileMapper;
import com.grash.model.File;
import com.grash.model.User;
import com.grash.model.enums.FileEntityType;
import com.grash.model.enums.FileType;
import com.grash.security.ClientIpResolver;
import com.grash.security.CurrentUser;
import com.grash.service.FileLibraryService;
import com.grash.service.FileService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;


@RestController
@Tag(name = "Files", description = "Operations on files")
@RequestMapping("/files")
@RequiredArgsConstructor
public class FileController {
    private final FileService fileService;
    private final FileMapper fileMapper;
    private final ClientIpResolver clientIpResolver;
    private final FileLibraryService fileLibraryService;

    @PostMapping(value = "/upload", produces = "application/json")
    public List<FileShowDTO> handleFileUpload(@Parameter(description = "Files to upload") @RequestParam("files") MultipartFile[] filesReq,
                                              @Parameter(description = "Whether files should be hidden (true/false)") @RequestParam("hidden") String hidden,
                                              @Parameter(description = "Type of file") @RequestParam("type") FileType fileType,
                                              @Parameter(hidden = true) @RequestParam(value = "bypass", required =
                                                      false) Boolean bypass,
                                              @Parameter(description = "Optional task ID to associate files with") @RequestParam(value = "taskId", required = false) Integer taskId,
                                              @Parameter(description = "Optional document title/identifier") @RequestParam(value = "title", required = false) String title,
                                              @Parameter(description = "Optional document description") @RequestParam(value = "description", required = false) String description,
                                              @Parameter(description = "Optional document category id") @RequestParam(value = "categoryId", required = false) Long categoryId,
                                              @Parameter(description = "Optional links, each as ENTITY_TYPE:id (e.g. ASSET:12)") @RequestParam(value = "links", required = false) List<String> links,
                                              @Parameter(hidden = true) @CurrentUser User user) {
        FileUploadMetadata metadata = toMetadata(title, description, categoryId, links);
        Collection<File> result = fileService.uploadFiles(filesReq, hidden, fileType, bypass, taskId, metadata, user);
        return result.stream().map(fileMapper::toShowDto).collect(Collectors.toList());
    }

    static FileUploadMetadata toMetadata(String title, String description, Long categoryId, List<String> links) {
        boolean noLinks = links == null || links.isEmpty();
        if ((title == null || title.isBlank()) && (description == null || description.isBlank())
                && categoryId == null && noLinks) {
            return null;
        }
        if (title != null && title.trim().length() > 255)
            throw new CustomException("Title too long", HttpStatus.BAD_REQUEST);
        FileUploadMetadata metadata = new FileUploadMetadata();
        metadata.setTitle(title == null || title.isBlank() ? null : title.trim());
        metadata.setDescription(description == null || description.isBlank() ? null : description.trim());
        metadata.setCategoryId(categoryId);
        if (!noLinks) {
            for (String link : links) {
                metadata.getLinks().add(parseLink(link));
            }
        }
        return metadata;
    }

    private static FileAssociationRequestDTO parseLink(String link) {
        String[] parts = link == null ? new String[0] : link.split(":");
        if (parts.length != 2) throw new CustomException("Invalid link " + link, HttpStatus.BAD_REQUEST);
        try {
            FileAssociationRequestDTO dto = new FileAssociationRequestDTO();
            dto.setEntityType(FileEntityType.valueOf(parts[0].trim()));
            dto.setEntityId(Long.parseLong(parts[1].trim()));
            return dto;
        } catch (IllegalArgumentException e) {
            throw new CustomException("Invalid link " + link, HttpStatus.BAD_REQUEST);
        }
    }

    @PostMapping("/library/search")
    @PreAuthorize("hasRole('ROLE_CLIENT')")
    public ResponseEntity<Page<FileLibraryItemDTO>> librarySearch(@Valid @RequestBody FileLibrarySearchDTO criteria,
                                                                  @Parameter(hidden = true) @CurrentUser User user) {
        return ResponseEntity.ok(fileLibraryService.search(criteria, user));
    }

    @GetMapping("/{id}/associations")
    @PreAuthorize("hasRole('ROLE_CLIENT')")
    public List<FileAssociationDTO> getAssociations(@PathVariable("id") Long id,
                                                    @Parameter(hidden = true) @CurrentUser User user) {
        return fileLibraryService.getAssociations(id, user);
    }

    @PostMapping("/{id}/associations")
    @PreAuthorize("hasRole('ROLE_CLIENT')")
    public List<FileAssociationDTO> addAssociation(@PathVariable("id") Long id,
                                                   @Valid @RequestBody FileAssociationRequestDTO request,
                                                   @Parameter(hidden = true) @CurrentUser User user) {
        return fileLibraryService.addAssociation(id, request, user);
    }

    @DeleteMapping("/{id}/associations/{entityType}/{entityId}")
    @PreAuthorize("hasRole('ROLE_CLIENT')")
    public List<FileAssociationDTO> removeAssociation(@PathVariable("id") Long id,
                                                      @PathVariable("entityType") FileEntityType entityType,
                                                      @PathVariable("entityId") Long entityId,
                                                      @Parameter(hidden = true) @CurrentUser User user) {
        return fileLibraryService.removeAssociation(id, entityType, entityId, user);
    }

    @PostMapping(value = "/upload/request-portal/{uuid}", produces = "application/json")
    public ResponseEntity<List<FileShowDTO>> uploadToRequestPortal(@Parameter(description = "Request portal UUID") @PathVariable("uuid") String uuid,
                                                                  @Parameter(description = "Files to upload") @RequestParam("files") MultipartFile[] filesReq,
                                                                  @Parameter(description = "Type of file") @RequestParam("type") FileType fileType,
                                                                  @Parameter(description = "reCAPTCHA token (required when a secret key is configured)")
                                                                  @RequestParam(value = "recaptchaToken", required = false) String recaptchaToken,
                                                                  HttpServletRequest req) {
        String clientIp = clientIpResolver.resolve(req);
        Collection<File> result = fileService.uploadToRequestPortal(uuid, filesReq, fileType, clientIp, recaptchaToken);
        List<FileShowDTO> response = result.stream().map(fileMapper::toShowDto).collect(Collectors.toList());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/search")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Page<FileShowDTO>> search(@Parameter(description = "Search criteria for filtering files") @RequestBody SearchCriteria searchCriteria,
                                                    @Parameter(hidden = true) @CurrentUser User user) {
        return ResponseEntity.ok(fileService.findBySearchCriteria(fileService.getSearchCriteria(user, searchCriteria))
                .map(fileMapper::toShowDto));
    }

    @GetMapping("/{id}")
    @PreAuthorize("permitAll()")
    public FileShowDTO getById(@PathVariable("id") Long id,
                               @Parameter(hidden = true) @CurrentUser User user) {
        return fileMapper.toShowDto(fileService.getById(id, user));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_CLIENT')")
    public FileShowDTO patch(@Parameter(description = "File fields to update") @Valid @RequestBody FilePatchDTO file,
                             @PathVariable("id") Long id,
                             @Parameter(hidden = true) @CurrentUser User user) {
        return fileMapper.toShowDto(fileService.patchFile(id, file, user));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ROLE_CLIENT')")
    public ResponseEntity<SuccessResponse> delete(@PathVariable("id") Long id,
                                                  @Parameter(hidden = true) @CurrentUser User user) {
        fileService.deleteByIdAndUser(id, user);
        return new ResponseEntity<>(new SuccessResponse(true, "Deleted successfully"),
                HttpStatus.OK);
    }
}
