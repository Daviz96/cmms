package com.grash.mapper;

import com.grash.dto.FileMiniDTO;
import com.grash.dto.FileShowDTO;
import com.grash.dto.FileThumbnailDTO;
import com.grash.dto.filelibrary.FileLibraryItemDTO;
import com.grash.factory.StorageServiceFactory;
import com.grash.model.File;
import com.grash.model.enums.FileFormat;
import com.grash.model.enums.FileType;
import com.grash.repository.FileRepository;
import com.grash.service.StorageService;
import com.grash.utils.Helper;
import net.coobird.thumbnailator.Thumbnails;
import org.mapstruct.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Mapper(componentModel = "spring")
public abstract class FileMapper {

    @Lazy
    @Autowired
    private StorageServiceFactory storageServiceFactory;
    @Lazy
    @Autowired
    private FileRepository fileRepository;

    private final Integer expirationInMinutes = 60 * 3;


    @Mappings({})
    public abstract FileMiniDTO toMiniDto(File model);

    public abstract FileShowDTO toShowDto(File model);

    @Mappings({
            @Mapping(target = "associations", ignore = true),
            @Mapping(target = "createdByName", ignore = true)
    })
    public abstract FileLibraryItemDTO toLibraryItemDto(File model);

    // void (not FileShowDTO) so MapStruct also applies it to subclasses such as FileLibraryItemDTO.
    @AfterMapping
    protected void toShowDto(File model, @MappingTarget FileShowDTO target) {
        target.setUrl(getSignedUrl(model));
        target.setDownloadUrl(storageServiceFactory.getStorageService().generateDownloadUrl(model, expirationInMinutes));
        String extension = FileFormat.extensionOf(model.getPath());
        target.setExtension(extension);
        target.setFormat(FileFormat.fromExtension(extension));
    }

    @AfterMapping
    protected FileMiniDTO toMiniDto(File model, @MappingTarget FileMiniDTO target) {
        target.setUrl(getSignedUrl(model));
        return target;
    }

    private String getSignedUrl(File file) {
        StorageService storageService = storageServiceFactory.getStorageService();
        // Use the File-aware overload so non-image attachments get Content-Disposition: attachment
        // on the presigned URL (MOD-004B stored-XSS mitigation).
        return storageService.generateSignedUrl(file, expirationInMinutes);
    }

    @Named("toThumbnailDto")
    public FileThumbnailDTO toThumbnailDto(File model) {
        if (model == null) return null;
        FileThumbnailDTO dto = new FileThumbnailDTO();
        dto.setId(model.getId());
        dto.setName(model.getName());
        dto.setUrl(getSignedUrl(model));
        dto.setThumbnailUrl(dto.getUrl());
        return dto;
    }

    //TODO generate thumbnail on upload and run once a migration for existing images instead of generating on the fly
    private String getThumbnailUrl(File file) {
        StorageService storageService = storageServiceFactory.getStorageService();

        if (file.getThumbnailPath() != null) {
            return storageService.generateSignedUrl(file.getThumbnailPath(), expirationInMinutes);
        }

        if (file.getType() != FileType.IMAGE) {
            return null;
        }

        try {
            byte[] originalBytes = storageService.download(file);
            ByteArrayInputStream inputStream = new ByteArrayInputStream(originalBytes);
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

            Thumbnails.of(inputStream)
                    .size(200, 200)
                    .outputFormat("jpg")
                    .toOutputStream(outputStream);

            byte[] thumbnailBytes = outputStream.toByteArray();

            Helper helper = new Helper();
            String thumbFileName = helper.generateString() + "_thumb.jpg";
            String folder = "";
            if (file.getPath().contains("/")) {
                folder = file.getPath().substring(0, file.getPath().lastIndexOf('/'));
            }

            String thumbnailPath = storageService.upload(thumbnailBytes, thumbFileName, folder);

            file.setThumbnailPath(thumbnailPath);
            fileRepository.save(file);

            return storageService.generateSignedUrl(thumbnailPath, expirationInMinutes);
        } catch (IOException e) {
            return null;
        }
    }
}
