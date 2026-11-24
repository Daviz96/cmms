package com.grash.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Optional;

/**
 * PATCH /files/{id}. Backward compatible: older clients (mobile) send only {@code name}. For the
 * optional document metadata {@code null} means "unchanged" and an empty string clears the value.
 * {@code categoryId}: absent = unchanged, {@code null} = clear, a number = set (Jackson maps an explicit
 * JSON null to {@code Optional.empty()} and leaves the field {@code null} when the key is absent).
 */
@Data
@Schema(description = "DTO for patching an existing file")
public class FilePatchDTO {
    @Schema(description = "Name")
    @NotNull
    @Size(max = 255)
    private String name;

    @Schema(description = "Document title/identifier; null = unchanged, empty = clear")
    @Size(max = 255)
    private String title;

    @Schema(description = "Document description; null = unchanged, empty = clear")
    @Size(max = 10000)
    private String description;

    @Schema(description = "Document category id; absent = unchanged, null = clear", type = "integer",
            format = "int64", nullable = true)
    private Optional<Long> categoryId;
}
