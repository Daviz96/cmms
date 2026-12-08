package com.grash.service;

import com.grash.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/** reCAPTCHA check shared by the two public endpoints of the request portal (v1.6.1). */
class RecaptchaServiceTest {

    private RestTemplate restTemplate;
    private MockRestServiceServer google;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        google = MockRestServiceServer.bindTo(restTemplate).build();
    }

    @Test
    void noSecretKey_isDisabled_andNeverCallsGoogle() {
        RecaptchaService service = new RecaptchaService("  ", restTemplate);
        assertFalse(service.isEnabled());
        assertDoesNotThrow(() -> service.verify(null));
        google.verify();
    }

    @Test
    void missingToken_is406_withoutCallingGoogle() {
        RecaptchaService service = new RecaptchaService("secret", restTemplate);
        CustomException e = assertThrows(CustomException.class, () -> service.verify(" "));
        assertEquals(HttpStatus.NOT_ACCEPTABLE, e.getHttpStatus());
        google.verify();
    }

    @Test
    void validToken_passes_andTheSecretTravelsInTheBodyNotInTheUrl() {
        google.expect(requestTo(RecaptchaService.VERIFY_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().formDataContains(java.util.Map.of("secret", "secret", "response", "tok")))
                .andRespond(withSuccess("{\"success\":true,\"hostname\":\"x\"}", MediaType.APPLICATION_JSON));
        new RecaptchaService("secret", restTemplate).verify("tok");
        google.verify();
    }

    @Test
    void rejectedToken_is400() {
        google.expect(requestTo(RecaptchaService.VERIFY_URL))
                .andRespond(withSuccess("{\"success\":false,\"error-codes\":[\"timeout-or-duplicate\"]}",
                        MediaType.APPLICATION_JSON));
        CustomException e = assertThrows(CustomException.class,
                () -> new RecaptchaService("secret", restTemplate).verify("reused"));
        assertEquals(HttpStatus.BAD_REQUEST, e.getHttpStatus());
    }

    @Test
    void googleUnreachable_is503_notA500() {
        google.expect(requestTo(RecaptchaService.VERIFY_URL)).andRespond(withServerError());
        CustomException e = assertThrows(CustomException.class,
                () -> new RecaptchaService("secret", restTemplate).verify("tok"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getHttpStatus());
    }
}
