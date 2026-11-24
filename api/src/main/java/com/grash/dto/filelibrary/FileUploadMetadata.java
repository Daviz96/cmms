package com.grash.dto.filelibrary;

import com.grash.model.enums.DocumentCategory;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** Optional document-center metadata sent with {@code POST /files/upload}; applied to every uploaded file. */
@Data
public class FileUploadMetadata {
    private String title;
    private String description;
    private DocumentCategory category;
    private List<FileAssociationRequestDTO> links = new ArrayList<>();
}
