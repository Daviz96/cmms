package com.grash.service;

import com.grash.dto.FilePatchDTO;
import com.grash.dto.filelibrary.FileAssociationRequestDTO;
import com.grash.dto.filelibrary.FileUploadMetadata;
import com.grash.dto.license.LicenseEntitlement;
import com.grash.exception.CustomException;
import com.grash.factory.StorageServiceFactory;
import com.grash.model.*;
import com.grash.model.enums.*;
import com.grash.repository.FileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Document center: metadata on PATCH (backward compatible with the mobile app) and validated upload with links. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FileDocumentCenterServiceTest {
    @Mock
    private FileRepository fileRepository;
    @Mock
    private StorageServiceFactory storageServiceFactory;
    @Mock
    private StorageService storageService;
    @Mock
    private LicenseService licenseService;
    @Mock
    private RateLimiterService rateLimiterService;
    @Mock
    private FileLibraryService fileLibraryService;
    @Mock
    private DocumentCategoryService documentCategoryService;
    @InjectMocks
    private FileService fileService;

    private User user;
    private DocumentCategory manual;
    private DocumentCategory schematics;

    @BeforeEach
    void setUp() {
        Role role = Role.builder().name("Admin").roleType(RoleType.ROLE_CLIENT).code(RoleCode.ADMIN)
                .createPermissions(new HashSet<>(Set.of(PermissionEntity.FILES)))
                .viewPermissions(new HashSet<>(Set.of(PermissionEntity.FILES)))
                .viewOtherPermissions(new HashSet<>(Set.of(PermissionEntity.FILES)))
                .editOtherPermissions(new HashSet<>(Set.of(PermissionEntity.FILES)))
                .deleteOtherPermissions(new HashSet<>()).build();
        SubscriptionPlan plan = SubscriptionPlan.builder().features(new HashSet<>(Set.of(PlanFeatures.FILE))).build();
        Subscription subscription = Subscription.builder().subscriptionPlan(plan).build();
        Company company = new Company("C", 1, subscription);
        company.setId(7L);
        user = new User();
        user.setId(1L);
        user.setRole(role);
        user.setCompany(company);
        when(licenseService.hasEntitlement(LicenseEntitlement.FILE_ATTACHMENTS)).thenReturn(true);
        when(rateLimiterService.tryConsumeFileUpload(anyString(), anyBoolean())).thenReturn(true);
        when(storageServiceFactory.getStorageService()).thenReturn(storageService);
        when(fileRepository.save(any(File.class))).thenAnswer(i -> i.getArgument(0));
        when(fileRepository.saveAndFlush(any(File.class))).thenAnswer(i -> i.getArgument(0));
        manual = category(11L, "DTR / instrukcja obsługi");
        schematics = category(12L, "Dokumentacja techniczna / schematy");
        when(documentCategoryService.getForCompany(11L, user)).thenReturn(manual);
        when(documentCategoryService.getForCompany(12L, user)).thenReturn(schematics);
        when(documentCategoryService.getForCompany(99L, user))
                .thenThrow(new CustomException("Document category not found", HttpStatus.BAD_REQUEST));
    }

    private static DocumentCategory category(Long id, String name) {
        DocumentCategory category = new DocumentCategory(name, null);
        category.setId(id);
        return category;
    }

    private File existing() {
        File file = new File("dtr.pdf", "company_7/uuid_dtr.pdf", FileType.OTHER, null, false);
        file.setTitle("DTR");
        file.setDescription("opis");
        file.setCategory(manual);
        when(fileRepository.findById(5L)).thenReturn(Optional.of(file));
        return file;
    }

    @Test
    void patch_withOnlyName_keepsMetadata() {
        File file = existing();
        FilePatchDTO dto = new FilePatchDTO();
        dto.setName("nowa nazwa.pdf");

        fileService.patchFile(5L, dto, user);

        assertEquals("nowa nazwa.pdf", file.getName());
        assertEquals("DTR", file.getTitle());
        assertEquals("opis", file.getDescription());
        assertSame(manual, file.getCategory());
    }

    @Test
    void patch_emptyStringsClear_valuesUpdate() {
        File file = existing();
        FilePatchDTO dto = new FilePatchDTO();
        dto.setName("dtr.pdf");
        dto.setTitle(" DTR Pressa 01 ");
        dto.setDescription("");
        dto.setCategoryId(Optional.empty());

        fileService.patchFile(5L, dto, user);

        assertEquals("DTR Pressa 01", file.getTitle());
        assertNull(file.getDescription());
        assertNull(file.getCategory());
    }

    @Test
    void patch_categoryOfAnotherCompanyOrUnknown_isBadRequest() {
        existing();
        FilePatchDTO dto = new FilePatchDTO();
        dto.setName("dtr.pdf");
        dto.setCategoryId(Optional.of(99L));
        CustomException ex = assertThrows(CustomException.class, () -> fileService.patchFile(5L, dto, user));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getHttpStatus());
    }

    @Test
    void patch_setsCategoryAndRenames() {
        File file = existing();
        FilePatchDTO dto = new FilePatchDTO();
        dto.setName("  Schemat szafy.pdf ");
        dto.setCategoryId(Optional.of(12L));

        fileService.patchFile(5L, dto, user);

        assertEquals("Schemat szafy.pdf", file.getName());
        assertSame(schematics, file.getCategory());
        assertEquals("company_7/uuid_dtr.pdf", file.getPath(), "renaming never moves the stored object");
    }

    @Test
    void patch_blankName_isBadRequest() {
        existing();
        FilePatchDTO dto = new FilePatchDTO();
        dto.setName("   ");
        CustomException ex = assertThrows(CustomException.class, () -> fileService.patchFile(5L, dto, user));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getHttpStatus());
    }

    @Test
    void upload_unknownCategory_failsBeforeTouchingTheStorage() {
        FileUploadMetadata metadata = new FileUploadMetadata();
        metadata.setCategoryId(99L);
        assertThrows(CustomException.class,
                () -> fileService.uploadFiles(oneFile(), "false", FileType.OTHER, false, null, metadata, user));
        verify(storageService, never()).upload(any(MultipartFile.class), anyString());
    }

    @Test
    void patchDto_categoryId_absentNullAndValueAreDistinguished() throws Exception {
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper()
                .registerModule(new com.fasterxml.jackson.datatype.jdk8.Jdk8Module());
        assertNull(mapper.readValue("{\"name\":\"a\"}", FilePatchDTO.class).getCategoryId());
        assertEquals(Optional.empty(),
                mapper.readValue("{\"name\":\"a\",\"categoryId\":null}", FilePatchDTO.class).getCategoryId());
        assertEquals(Optional.of(12L),
                mapper.readValue("{\"name\":\"a\",\"categoryId\":12}", FilePatchDTO.class).getCategoryId());
    }

    private MultipartFile[] oneFile() {
        return new MultipartFile[]{new MockMultipartFile("files", "Schemat elektryczny.pdf",
                "application/pdf", new byte[]{1, 2, 3})};
    }

    @Test
    void upload_invalidLink_failsBeforeTouchingTheStorage() {
        FileUploadMetadata metadata = new FileUploadMetadata();
        FileAssociationRequestDTO link = new FileAssociationRequestDTO();
        link.setEntityType(FileEntityType.ASSET);
        link.setEntityId(99L);
        metadata.getLinks().add(link);
        when(fileLibraryService.validateLinks(anyCollection(), eq(user)))
                .thenThrow(new CustomException("Forbidden", HttpStatus.FORBIDDEN));

        assertThrows(CustomException.class,
                () -> fileService.uploadFiles(oneFile(), "false", FileType.OTHER, false, null, metadata, user));
        verify(storageService, never()).upload(any(MultipartFile.class), anyString());
        verify(fileRepository, never()).save(any());
    }

    @Test
    void upload_withMetadataAndLinks_setsFieldsAndLinksEachFile() {
        FileUploadMetadata metadata = new FileUploadMetadata();
        metadata.setTitle("Schemat Homag");
        metadata.setDescription("Szafa sterownicza");
        metadata.setCategoryId(12L);
        FileAssociationRequestDTO link = new FileAssociationRequestDTO();
        link.setEntityType(FileEntityType.ASSET);
        link.setEntityId(3L);
        metadata.getLinks().add(link);
        when(fileLibraryService.validateLinks(anyCollection(), eq(user))).thenReturn(List.of(link));
        when(storageService.upload(any(MultipartFile.class), anyString())).thenReturn("company_7/uuid_Schemat.pdf");

        Collection<File> result = fileService.uploadFiles(oneFile(), "false", FileType.OTHER, false, null, metadata, user);

        File saved = result.iterator().next();
        assertEquals("Schemat elektryczny.pdf", saved.getName(), "the file name is never replaced by the title");
        assertEquals("Schemat Homag", saved.getTitle());
        assertEquals("Szafa sterownicza", saved.getDescription());
        assertSame(schematics, saved.getCategory());
        verify(fileLibraryService).linkValidated(saved, List.of(link));
    }

    @Test
    void upload_withoutMetadata_behavesAsBefore() {
        when(storageService.upload(any(MultipartFile.class), anyString())).thenReturn("company_7/uuid_a.pdf");

        Collection<File> result = fileService.uploadFiles(oneFile(), "true", FileType.OTHER, false, null, user);

        File saved = result.iterator().next();
        assertTrue(saved.isHidden());
        assertNull(saved.getTitle());
        verifyNoInteractions(fileLibraryService);
    }
}
