package com.grash.dto.filelibrary;

import com.grash.model.enums.FileEntityType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "An entity a document is linked to")
public class FileAssociationDTO {
    private FileEntityType entityType;

    private Long entityId;

    private FileAssociationRelation relation;

    @Schema(description = "False when the current user cannot view the entity: label fields are then null")
    private boolean visible;

    @Schema(description = "Entity name/title; null when not visible")
    private String label;

    @Schema(description = "Entity custom id (e.g. work order number); null when not visible")
    private String customId;

    @Schema(description = "For work orders/requests/PMs: name of their asset when visible")
    private String assetName;
}
