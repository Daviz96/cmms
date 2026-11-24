package com.grash.repository;

import com.grash.model.DocumentCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DocumentCategoryRepository extends JpaRepository<DocumentCategory, Long> {

    Collection<DocumentCategory> findByCompanySettings_IdOrderByNameAsc(Long companySettingsId);

    Optional<DocumentCategory> findByNameIgnoreCaseAndCompanySettings_Id(String name, Long companySettingsId);

    /** Number of files using each document category of the company (categories in use only). */
    @Query(value = "SELECT f.document_category_id AS categoryId, count(*) AS count FROM file f "
            + "JOIN document_category dc ON dc.id = f.document_category_id "
            + "WHERE dc.company_settings_id = :companySettingsId GROUP BY f.document_category_id",
            nativeQuery = true)
    List<UsageRow> countUsage(@Param("companySettingsId") Long companySettingsId);

    @Query(value = "SELECT count(*) FROM file WHERE document_category_id = :id", nativeQuery = true)
    long countFiles(@Param("id") Long id);

    interface UsageRow {
        Long getCategoryId();

        Long getCount();
    }
}
