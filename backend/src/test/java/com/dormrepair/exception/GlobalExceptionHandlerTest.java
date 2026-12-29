package com.dormrepair.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void methodSecurityAccessDeniedReturns403() {
        ResponseEntity<?> response = handler.handleAccessDenied(new AccessDeniedException("Access Denied"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void duplicateKeyReturns409() {
        ResponseEntity<?> response = handler.handleDuplicateKey(
                new DuplicateKeyException("Duplicate entry 'admin' for key 'uk_sys_user_username'"));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }

    @Test
    void maxUploadSizeExceededReturns400() {
        ResponseEntity<?> response = handler.handleMaxUploadSize(new MaxUploadSizeExceededException(5L * 1024 * 1024));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void multipartErrorReturns400() {
        ResponseEntity<?> response = handler.handleMultipartException(new MultipartException("Invalid multipart"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }
}
