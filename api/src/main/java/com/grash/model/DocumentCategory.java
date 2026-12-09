package com.grash.model;

import com.grash.model.abstracts.CategoryAbstract;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Category of a document in the document center (Pliki). Managed by the company in Kategorie &gt; Dokumenty;
 * a category used by at least one file cannot be deleted.
 */
@Entity
@Data
@NoArgsConstructor
@Schema(description = "Document category of the document center")
public class DocumentCategory extends CategoryAbstract {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Schema(description = "Unique identifier", accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    public DocumentCategory(String name, CompanySettings companySettings) {
        super(name, companySettings);
    }
}
