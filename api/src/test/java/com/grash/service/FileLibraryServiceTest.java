package com.grash.service;

import com.grash.dto.filelibrary.FileAssociationRequestDTO;
import com.grash.dto.filelibrary.FileLibrarySearchDTO;
import com.grash.exception.CustomException;
import com.grash.model.*;
import com.grash.model.enums.*;
import com.grash.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileLibraryServiceTest {
    @Mock
    private FileLibraryRepository fileLibraryRepository;
    @Mock
    private FileRepository fileRepository;
    @Mock
    private AssetRepository assetRepository;
    @InjectMocks
    private FileLibraryService service;

    private User user(RoleCode code, Set<PermissionEntity> view, Set<PermissionEntity> viewOther,
                      Set<PermissionEntity> editOther) {
        Role role = Role.builder().name("r").roleType(RoleType.ROLE_CLIENT).code(code)
                .createPermissions(new HashSet<>()).viewPermissions(new HashSet<>(view))
                .viewOtherPermissions(new HashSet<>(viewOther)).editOtherPermissions(new HashSet<>(editOther))
                .deleteOtherPermissions(new HashSet<>()).build();
        Company company = new Company();
        company.setId(3L);
        User user = new User();
        user.setId(11L);
        user.setRole(role);
        user.setCompany(company);
        return user;
    }

    @Test
    void search_withoutViewFiles_isForbidden() {
        User user = user(RoleCode.TECHNICIAN, Set.of(PermissionEntity.ASSETS), Set.of(), Set.of());
        CustomException ex = assertThrows(CustomException.class, () -> service.search(new FileLibrarySearchDTO(), user));
        assertEquals(HttpStatus.FORBIDDEN, ex.getHttpStatus());
        verifyNoInteractions(fileLibraryRepository);
    }

    @Test
    void orphans_forNonAdmin_isForbidden() {
        User user = user(RoleCode.LIMITED_ADMIN, Set.of(PermissionEntity.FILES), Set.of(PermissionEntity.FILES), Set.of());
        FileLibrarySearchDTO criteria = new FileLibrarySearchDTO();
        criteria.setOrphansOnly(true);
        CustomException ex = assertThrows(CustomException.class, () -> service.search(criteria, user));
        assertEquals(HttpStatus.FORBIDDEN, ex.getHttpStatus());
    }

    @Test
    void search_withoutViewOtherFiles_restrictsToOwnFiles_andCapsPageSize() {
        User user = user(RoleCode.TECHNICIAN, Set.of(PermissionEntity.FILES), Set.of(), Set.of());
        when(fileLibraryRepository.count(any())).thenReturn(0L);
        FileLibrarySearchDTO criteria = new FileLibrarySearchDTO();
        criteria.setPageSize(10_000);

        var page = service.search(criteria, user);

        ArgumentCaptor<FileLibraryRepository.Where> where = ArgumentCaptor.forClass(FileLibraryRepository.Where.class);
        verify(fileLibraryRepository).count(where.capture());
        assertTrue(where.getValue().sql().contains("f.created_by = "));
        assertTrue(where.getValue().params().containsValue(11L));
        assertEquals(FileLibraryService.MAX_PAGE_SIZE, page.getSize());
    }

    @Test
    void addAssociation_requiresEditOnTheFile() {
        User user = user(RoleCode.TECHNICIAN, Set.of(PermissionEntity.FILES), Set.of(PermissionEntity.FILES), Set.of());
        File file = new File("a.pdf", "p/uuid_a.pdf", FileType.OTHER, null, false);
        file.setId(5L);
        file.setCreatedBy(99L);
        when(fileRepository.findById(5L)).thenReturn(Optional.of(file));
        FileAssociationRequestDTO dto = new FileAssociationRequestDTO();
        dto.setEntityType(FileEntityType.ASSET);
        dto.setEntityId(1L);

        CustomException ex = assertThrows(CustomException.class, () -> service.addAssociation(5L, dto, user));
        assertEquals(HttpStatus.FORBIDDEN, ex.getHttpStatus());
        verifyNoInteractions(assetRepository);
        verify(fileLibraryRepository, never()).addLink(any(), anyLong(), anyLong());
    }

    @Test
    void validateLinks_deduplicates_andRejectsIncompleteLinks() {
        User user = user(RoleCode.ADMIN, Set.of(PermissionEntity.FILES), Set.of(), Set.of(PermissionEntity.ASSETS));
        Asset asset = new Asset();
        asset.setId(1L);
        when(assetRepository.findById(1L)).thenReturn(Optional.of(asset));
        FileAssociationRequestDTO a = new FileAssociationRequestDTO();
        a.setEntityType(FileEntityType.ASSET);
        a.setEntityId(1L);
        FileAssociationRequestDTO b = new FileAssociationRequestDTO();
        b.setEntityType(FileEntityType.ASSET);
        b.setEntityId(1L);

        assertEquals(1, service.validateLinks(List.of(a, b), user).size());

        FileAssociationRequestDTO broken = new FileAssociationRequestDTO();
        broken.setEntityType(FileEntityType.ASSET);
        CustomException ex = assertThrows(CustomException.class, () -> service.validateLinks(List.of(broken), user));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getHttpStatus());
    }

    @Test
    void helpers_escapeLikeWildcards_andBuildAnchoredRegex() {
        assertEquals("100\\%\\_a\\\\", FileLibraryService.escapeLike("100%_a\\"));
        assertEquals("\\.(jpg|pdf)$", FileLibraryService.extensionRegex(List.of("pdf", "jpg")));
    }
}
