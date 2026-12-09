package com.grash.dto.filelibrary;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** Optional document-center metadata sent with {@code POST /files/upload}; applied to every uploaded file. */
@Data
public class FileUploadMetadata {
    private String title;
    private String description;
    /** Id of a document category of the user's company. */
    private Long categoryId;
    private List<FileAssociationRequestDTO> links = new ArrayList<>();
}
