package com.grash.dto.documentcategory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Number of documents using a document category")
public class DocumentCategoryUsageDTO {
    private Long categoryId;
    private long count;
}
