package com.grash.dto.filelibrary;

import com.grash.dto.FileShowDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "Document center row: file details plus its links")
public class FileLibraryItemDTO extends FileShowDTO {
    private List<FileAssociationDTO> associations = new ArrayList<>();

    @Schema(description = "Display name of the uploader, when in the same company")
    private String createdByName;
}
