package com.grash.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.grash.exception.CustomException;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Server-side check of the reCAPTCHA token sent by the public request portal.
 *
 * <p>Used by both public portal endpoints: request creation and attachment upload. A token is
 * single use, so the portal asks for a new one before each call.</p>
 *
 * <p>When no secret key is configured, {@link #verify} does nothing: same behaviour as before for
 * installations that do not use reCAPTCHA.</p>
 */
@Service
@Slf4j
public class RecaptchaService {

    static final String VERIFY_URL = "https://www.google.com/recaptcha/api/siteverify";

    private final String secretKey;
    private final RestTemplate restTemplate;

    @Autowired
    public RecaptchaService(@Value("${security.recaptcha-secret-key:}") String secretKey) {
        this(secretKey, new RestTemplate());
    }

    RecaptchaService(String secretKey, RestTemplate restTemplate) {
        this.secretKey = secretKey;
        this.restTemplate = restTemplate;
    }

    public boolean isEnabled() {
        return secretKey != null && !secretKey.isBlank();
    }

    /**
     * @throws CustomException 406 when the token is missing, 400 when Google rejects it,
     *                         503 when Google cannot be reached.
     */
    public void verify(String token) {
        if (!isEnabled()) {
            return;
        }
        if (token == null || token.isBlank()) {
            throw new CustomException("Recaptcha token missing", HttpStatus.NOT_ACCEPTABLE);
        }
        // Form body, not query string: the secret must not end up in proxy or access logs.
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("secret", secretKey);
        form.add("response", token);
        RecaptchaResponse response;
        try {
            response = restTemplate.postForObject(VERIFY_URL, form, RecaptchaResponse.class);
        } catch (RestClientException e) {
            log.warn("reCAPTCHA verification unavailable: {}", e.getMessage());
            throw new CustomException("reCAPTCHA verification unavailable", HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (response == null || !response.isSuccess()) {
            throw new CustomException("reCAPTCHA verification failed", HttpStatus.BAD_REQUEST);
        }
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class RecaptchaResponse {
        private boolean success;
    }
}
