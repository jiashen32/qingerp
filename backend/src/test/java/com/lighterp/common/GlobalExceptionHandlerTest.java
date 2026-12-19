package com.lighterp.common;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 全局异常处理单元测试：超出容器上传上限与唯一键冲突均转为 4xx 业务错误，而非 500。
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void maxUploadSizeExceededMapsToBadRequest() {
        ResponseEntity<Result<Void>> r = handler.handleUpload(new MaxUploadSizeExceededException(5L * 1024 * 1024));
        assertThat(r.getStatusCode().value()).isEqualTo(400);
        assertThat(r.getBody()).isNotNull();
        assertThat(r.getBody().getMsg()).contains("大小");
    }

    @Test
    void duplicateKeyMapsToConflictNotServerError() {
        ResponseEntity<Result<Void>> r = handler.handleDuplicate(new DuplicateKeyException(
                "Duplicate entry 'abc' for key 'sys_user.uk_username'"));
        assertThat(r.getStatusCode().is4xxClientError()).isTrue();
        assertThat(r.getBody()).isNotNull();
        // 不向客户端泄露数据库约束名/字段值
        assertThat(r.getBody().getMsg()).doesNotContain("uk_username");
        assertThat(r.getBody().getMsg()).doesNotContain("Duplicate entry");
    }
}
