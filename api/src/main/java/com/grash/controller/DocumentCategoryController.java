package com.grash.controller;

import com.grash.dto.CategoryPatchDTO;
import com.grash.dto.SuccessResponse;
import com.grash.dto.documentcategory.DocumentCategoryUsageDTO;
import com.grash.exception.CustomException;
import com.grash.model.DocumentCategory;
import com.grash.model.User;
import com.grash.model.enums.PermissionEntity;
import com.grash.security.CurrentUser;
import com.grash.service.DocumentCategoryService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;

/**
 * Document categories of the document center. Same permission model as the other categories
 * (PermissionEntity.CATEGORIES), restricted to the user's company. Reading the list is also allowed to
 * whoever can view files, because the document center needs it for its filters and forms.
 */
@RestController
@RequestMapping("/document-categories")
@Tag(name = "Document Categories", description = "Operations on document categories")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ROLE_CLIENT')")
public class DocumentCategoryController {

    private final DocumentCategoryService documentCategoryService;

    @GetMapping("")
    public Collection<DocumentCategory> getAll(@Parameter(hidden = true) @CurrentUser User user) {
        if (!canRead(user)) throw new CustomException("Access Denied", HttpStatus.FORBIDDEN);
        return documentCategoryService.findByCompanySettings(user.getCompany().getCompanySettings().getId());
    }

    @GetMapping("/usage")
    public List<DocumentCategoryUsageDTO> usage(@Parameter(hidden = true) @CurrentUser User user) {
        if (!canRead(user)) throw new CustomException("Access Denied", HttpStatus.FORBIDDEN);
        return documentCategoryService.usage(user);
    }

    @PostMapping("")
    public DocumentCategory create(@Parameter(description = "Document category to create") @Valid @RequestBody CategoryPatchDTO request,
                                   @Parameter(hidden = true) @CurrentUser User user) {
        if (!user.getRole().getCreatePermissions().contains(PermissionEntity.CATEGORIES))
            throw new CustomException("Access denied", HttpStatus.FORBIDDEN);
        return documentCategoryService.create(request.getName(), request.getDescription(), user);
    }

    @PatchMapping("/{id}")
    public DocumentCategory patch(@Parameter(description = "Document category fields to update") @Valid @RequestBody CategoryPatchDTO request,
                                  @PathVariable("id") Long id,
                                  @Parameter(hidden = true) @CurrentUser User user) {
        DocumentCategory category = documentCategoryService.getForCompanyOrNotFound(id, user);
        if (!category.canBeEditedBy(user)) throw new CustomException("Access denied", HttpStatus.FORBIDDEN);
        return documentCategoryService.update(category, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<SuccessResponse> delete(@PathVariable("id") Long id,
                                                  @Parameter(hidden = true) @CurrentUser User user) {
        DocumentCategory category = documentCategoryService.getForCompanyOrNotFound(id, user);
        if (!category.canBeDeletedBy(user)) throw new CustomException("Forbidden", HttpStatus.FORBIDDEN);
        documentCategoryService.delete(category);
        return new ResponseEntity<>(new SuccessResponse(true, "Deleted successfully"), HttpStatus.OK);
    }

    private static boolean canRead(User user) {
        return user.getRole().getViewPermissions().contains(PermissionEntity.CATEGORIES)
                || user.getRole().getViewPermissions().contains(PermissionEntity.FILES);
    }
}
