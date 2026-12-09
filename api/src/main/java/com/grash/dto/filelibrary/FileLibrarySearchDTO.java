package com.grash.dto.filelibrary;

import com.grash.model.enums.FileEntityType;
import com.grash.model.enums.FileFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Typed search request of the document center. Unlike {@code /files/search} it accepts no arbitrary
 * field paths: every predicate is built server side on top of the same security base (company,
 * view-other FILES, hidden rule).
 */
@Data
@Schema(description = "Document center search criteria")
public class FileLibrarySearchDTO {
    @Schema(description = "Free text, matched on title, file name and description (accent-insensitive)")
    private String query;

    @Schema(description = "Tab: DOCUMENTS (default), PHOTOS or ALL")
    private FileLibraryView view = FileLibraryView.DOCUMENTS;

    @Schema(description = "Ids of document categories (any of)")
    private List<Long> categoryIds = new ArrayList<>();

    @Schema(description = "Also (or only, with no categoryIds) documents without category")
    private boolean uncategorized;

    private List<FileFormat> formats = new ArrayList<>();

    @Schema(description = "Ids of the users who uploaded the files")
    private List<Long> createdBy = new ArrayList<>();

    @Schema(description = "Upload date lower bound (inclusive)")
    private Instant createdFrom;

    @Schema(description = "Upload date upper bound (inclusive)")
    private Instant createdTo;

    @Schema(description = "Entity filter: type of the entity the documents are linked to")
    private FileEntityType entityType;

    @Schema(description = "Entity filter: id of the entity")
    private Long entityId;

    @Schema(description = "Location filter, used when no specific entity is selected")
    private Long locationId;

    @Schema(description = "Asset category filter, used when no specific entity is selected")
    private Long assetCategoryId;

    @Schema(description = "Also return documents of work orders, requests and preventive maintenances of the "
            + "selected asset/location (default true)")
    private Boolean includeDerived = true;

    @Schema(description = "Also include sub-assets / sub-locations (default true)")
    private Boolean includeChildren = true;

    @Schema(description = "Only documents without any link")
    private boolean unlinkedOnly = false;

    @Schema(description = "Administrators only: hidden files without any reference, older than 24 hours")
    private boolean orphansOnly = false;

    private int pageNum = 0;

    private int pageSize = 10;

    @Schema(description = "createdAt (default), name or id")
    private String sortField = "createdAt";

    private Sort.Direction direction = Sort.Direction.DESC;
}
