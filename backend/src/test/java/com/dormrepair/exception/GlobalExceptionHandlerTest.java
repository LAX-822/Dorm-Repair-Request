package com.dormrepair.exception;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 【代码分类】接口层（REST 异常状态码映射单元测试）—— 成员 2 负责
 * 【核心功能】验证越权 403、唯一键冲突 409 及文件上传超限等异常到标准 HTTP 状态码的映射契约。
 */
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
