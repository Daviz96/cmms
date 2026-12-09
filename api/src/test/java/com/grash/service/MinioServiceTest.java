package com.grash.service;

import com.grash.model.File;
import com.grash.model.enums.FileType;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * MOD-004B — verifies the stored-XSS mitigation: presigned URLs for non-image attachments carry
 * {@code response-content-disposition=attachment} (forcing download), while images stay inline so
 * previews keep working.
 */
class MinioServiceTest {

    private File file(FileType type) {
        return new File("f", "folder/uuid_f", type, null, false);
    }

    private MinioService configuredService(MinioClient client) {
        // Upstream added a CacheService dependency to MinioService. Use a pass-through mock so the
        // underlying signed-URL generation (and the MinioClient call it makes) still runs under test.
        CacheService cacheService = mock(CacheService.class);
        when(cacheService.getCachedOrGenerateSignedUrl(any(), anyLong(), any()))
                .thenAnswer(invocation -> ((Supplier<String>) invocation.getArgument(2)).get());
        when(cacheService.getCachedOrGenerateSignedUrl(any(), anyString(), anyLong(), any()))
                .thenAnswer(invocation -> ((Supplier<String>) invocation.getArgument(3)).get());
        MinioService service = new MinioService(cacheService);
        ReflectionTestUtils.setField(service, "minioClient", client);
        ReflectionTestUtils.setField(service, "minioBucket", "bucket");
        ReflectionTestUtils.setField(service, "minioEndpoint", "http://minio:9000");
        ReflectionTestUtils.setField(service, "minioPublicEndpoint", "");
        return service;
    }

    @Test
    void responseHeaderOverrides_forcesAttachmentForNonImageOnly() {
        // MOD-004B: non-images are always downloaded; images stay inline. Document center: both carry
        // the file name instead of the storage key.
        String image = MinioService.responseHeaderOverrides(file(FileType.IMAGE)).get("response-content-disposition");
        String other = MinioService.responseHeaderOverrides(file(FileType.OTHER)).get("response-content-disposition");
        assertTrue(image.startsWith("inline;"), image);
        assertTrue(other.startsWith("attachment;"), other);
        assertTrue(other.contains("filename*=UTF-8''f"), other);
    }

    @Test
    void generateDownloadUrl_image_forcesAttachmentWithName() throws Exception {
        MinioClient client = mock(MinioClient.class);
        when(client.getPresignedObjectUrl(any())).thenReturn("http://minio:9000/bucket/key");
        MinioService service = configuredService(client);
        File image = new File("Zdjęcie łożyska.jpg", "company_1/123e4567-e89b-12d3-a456-426614174000_Zdj_cie___o_yska.jpg",
                FileType.IMAGE, null, false);

        service.generateDownloadUrl(image, 10);

        ArgumentCaptor<GetPresignedObjectUrlArgs> captor = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(client).getPresignedObjectUrl(captor.capture());
        String disposition = captor.getValue().extraQueryParams().get("response-content-disposition").iterator().next();
        assertTrue(disposition.startsWith("attachment;"), disposition);
        assertTrue(disposition.contains("filename*=UTF-8''Zdj%C4%99cie%20%C5%82o%C5%BCyska.jpg"), disposition);
    }

    @Test
    void generateSignedUrl_nonImage_appliesAttachmentDisposition() throws Exception {
        MinioClient client = mock(MinioClient.class);
        when(client.getPresignedObjectUrl(any())).thenReturn("http://minio:9000/bucket/key");
        MinioService service = configuredService(client);

        service.generateSignedUrl(file(FileType.OTHER), 10);

        ArgumentCaptor<GetPresignedObjectUrlArgs> captor = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(client).getPresignedObjectUrl(captor.capture());
        String disposition = captor.getValue().extraQueryParams().get("response-content-disposition").iterator().next();
        assertTrue(disposition.startsWith("attachment;"), disposition);
    }

    @Test
    void generateSignedUrl_image_staysInline() throws Exception {
        MinioClient client = mock(MinioClient.class);
        when(client.getPresignedObjectUrl(any())).thenReturn("http://minio:9000/bucket/key");
        MinioService service = configuredService(client);

        service.generateSignedUrl(file(FileType.IMAGE), 10);

        ArgumentCaptor<GetPresignedObjectUrlArgs> captor = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(client).getPresignedObjectUrl(captor.capture());
        String disposition = captor.getValue().extraQueryParams().get("response-content-disposition").iterator().next();
        assertTrue(disposition.startsWith("inline;"), disposition);
        assertFalse(disposition.contains("attachment"), disposition);
    }
}
