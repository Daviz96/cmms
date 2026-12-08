package com.grash.service;

import com.grash.exception.CustomException;
import com.grash.factory.StorageServiceFactory;
import com.grash.model.Company;
import com.grash.model.File;
import com.grash.model.RequestPortal;
import com.grash.model.enums.FileType;
import com.grash.repository.FileRepository;
import io.github.bucket4j.Bucket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Public upload of the request portal: rate limit, then reCAPTCHA, then storage (v1.6.1). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FilePortalUploadServiceTest {
    @Mock
    private FileRepository fileRepository;
    @Mock
    private StorageServiceFactory storageServiceFactory;
    @Mock
    private StorageService storageService;
    @Mock
    private RateLimiterService rateLimiterService;
    @Mock
    private RequestPortalService requestPortalService;
    @Mock
    private RecaptchaService recaptchaService;
    @Mock
    private Bucket bucket;
    @InjectMocks
    private FileService fileService;

    private final MultipartFile[] photo = {
            new MockMultipartFile("files", "zdjecie.jpg", "image/jpeg", new byte[]{1, 2, 3})};

    @BeforeEach
    void setUp() {
        when(rateLimiterService.resolveFileUploadBucket("203.0.113.7")).thenReturn(bucket);
        when(bucket.tryConsume(1)).thenReturn(true);
        Company company = new Company();
        company.setId(2L);
        RequestPortal portal = new RequestPortal();
        portal.setUuid("portal-uuid");
        portal.setCompany(company);
        when(requestPortalService.findByUuidByUser("portal-uuid")).thenReturn(Optional.of(portal));
        when(storageServiceFactory.getStorageService()).thenReturn(storageService);
        when(storageService.upload(any(MultipartFile.class), anyString())).thenReturn("company 2/request-portal/x.jpg");
        when(fileRepository.save(any(File.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void validToken_uploadsTheFile() {
        Collection<File> files = fileService.uploadToRequestPortal("portal-uuid", photo, FileType.IMAGE,
                "203.0.113.7", "tok");
        assertEquals(1, files.size());
        verify(recaptchaService).verify("tok");
        verify(storageService).upload(any(MultipartFile.class), eq("company 2/request-portal/portal-uuid"));
    }

    @Test
    void rejectedToken_nothingReachesTheStorage() {
        doThrow(new CustomException("reCAPTCHA verification failed", HttpStatus.BAD_REQUEST))
                .when(recaptchaService).verify("bad");
        CustomException e = assertThrows(CustomException.class, () ->
                fileService.uploadToRequestPortal("portal-uuid", photo, FileType.IMAGE, "203.0.113.7", "bad"));
        assertEquals(HttpStatus.BAD_REQUEST, e.getHttpStatus());
        verifyNoInteractions(storageService);
        verify(fileRepository, never()).save(any());
    }

    @Test
    void rateLimited_is429_beforeCallingGoogle() {
        when(bucket.tryConsume(1)).thenReturn(false);
        CustomException e = assertThrows(CustomException.class, () ->
                fileService.uploadToRequestPortal("portal-uuid", photo, FileType.IMAGE, "203.0.113.7", "tok"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getHttpStatus());
        verifyNoInteractions(recaptchaService, storageService);
    }
}
