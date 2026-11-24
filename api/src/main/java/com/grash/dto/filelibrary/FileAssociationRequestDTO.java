package com.grash.dto.filelibrary;

import com.grash.model.enums.FileEntityType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Data
@Schema(description = "Link a document to an entity")
public class FileAssociationRequestDTO {
    @NotNull
    private FileEntityType entityType;

    @NotNull
    private Long entityId;
}
