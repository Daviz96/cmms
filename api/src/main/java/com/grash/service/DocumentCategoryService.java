package com.grash.service;

import com.grash.dto.CategoryPatchDTO;
import com.grash.dto.documentcategory.DocumentCategoryUsageDTO;
import com.grash.exception.CustomException;
import com.grash.model.DocumentCategory;
import com.grash.model.User;
import com.grash.repository.DocumentCategoryRepository;
import com.grash.utils.Sanitizer;
import lombok.RequiredArgsConstructor;
import org.jsoup.parser.Parser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Document categories managed by the company (Kategorie &gt; Dokumenty). Names are free text written by the
 * company in its own language, unique per company (case-insensitive). A category used by at least one file
 * cannot be deleted: the check here answers 400 (409 is the optimistic-lock conflict for the web client), the foreign key
 * {@code fk_file_document_category} guarantees it at database level.
 */
@Service
@RequiredArgsConstructor
public class DocumentCategoryService {
    static final int MAX_NAME_LENGTH = 255;

    private final DocumentCategoryRepository documentCategoryRepository;

    public Collection<DocumentCategory> findByCompanySettings(Long companySettingsId) {
        return documentCategoryRepository.findByCompanySettings_IdOrderByNameAsc(companySettingsId);
    }

    public Optional<DocumentCategory> findById(Long id) {
        return documentCategoryRepository.findById(id);
    }

    @Transactional
    public DocumentCategory create(String name, String description, User user) {
        Long companySettingsId = user.getCompany().getCompanySettings().getId();
        String cleanName = validName(name);
        assertNameFree(cleanName, companySettingsId, null);
        DocumentCategory category = new DocumentCategory(cleanName, user.getCompany().getCompanySettings());
        category.setDescription(cleanDescription(description));
        return documentCategoryRepository.save(category);
    }

    @Transactional
    public DocumentCategory update(DocumentCategory saved, CategoryPatchDTO patch) {
        String cleanName = validName(patch.getName());
        assertNameFree(cleanName, saved.getCompanySettings().getId(), saved.getId());
        saved.setName(cleanName);
        saved.setDescription(cleanDescription(patch.getDescription()));
        return documentCategoryRepository.save(saved);
    }

    @Transactional
    public void delete(DocumentCategory category) {
        long used = documentCategoryRepository.countFiles(category.getId());
        if (used > 0) {
            throw new CustomException("Document category used by " + used + " documents", HttpStatus.BAD_REQUEST);
        }
        documentCategoryRepository.delete(category);
    }

    public List<DocumentCategoryUsageDTO> usage(User user) {
        return documentCategoryRepository.countUsage(user.getCompany().getCompanySettings().getId()).stream()
                .map(row -> new DocumentCategoryUsageDTO(row.getCategoryId(), row.getCount()))
                .toList();
    }

    /**
     * Resolves a category id sent with a file (upload or edit). The category must belong to the user's
     * company; an id of another company gets the same answer as an unknown id.
     */
    public DocumentCategory getForCompany(Long id, User user) {
        if (id == null) return null;
        return findInCompany(id, user)
                .orElseThrow(() -> new CustomException("Document category not found", HttpStatus.BAD_REQUEST));
    }

    /** Same lookup for the management endpoints, answered 404. */
    public DocumentCategory getForCompanyOrNotFound(Long id, User user) {
        return findInCompany(id, user)
                .orElseThrow(() -> new CustomException("Document category not found", HttpStatus.NOT_FOUND));
    }

    private Optional<DocumentCategory> findInCompany(Long id, User user) {
        Long companySettingsId = user.getCompany().getCompanySettings().getId();
        return documentCategoryRepository.findByCompanySettings_IdOrderByNameAsc(companySettingsId).stream()
                .filter(category -> category.getId().equals(id))
                .findFirst();
    }

    private void assertNameFree(String name, Long companySettingsId, Long currentId) {
        documentCategoryRepository.findByNameIgnoreCaseAndCompanySettings_Id(name, companySettingsId)
                .filter(other -> !other.getId().equals(currentId))
                .ifPresent(other -> {
                    throw new CustomException("Document category with same name already exists",
                            HttpStatus.NOT_ACCEPTABLE);
                });
    }

    /** Markup is stripped; entities are decoded so that "BHP &amp; PPOŻ" stays readable (React escapes output). */
    static String cleanText(String value) {
        if (value == null) return null;
        String cleaned = Sanitizer.cleanText(value);
        return cleaned == null ? null : Parser.unescapeEntities(cleaned, false).trim();
    }

    static String validName(String name) {
        String cleaned = cleanText(name);
        if (cleaned == null || cleaned.isEmpty())
            throw new CustomException("Name is required", HttpStatus.BAD_REQUEST);
        if (cleaned.length() > MAX_NAME_LENGTH) throw new CustomException("Name too long", HttpStatus.BAD_REQUEST);
        return cleaned;
    }

    private static String cleanDescription(String description) {
        String cleaned = cleanText(description);
        return cleaned == null || cleaned.isEmpty() ? null : cleaned;
    }
}
