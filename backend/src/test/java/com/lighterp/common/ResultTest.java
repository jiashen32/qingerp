package com.lighterp.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ResultTest {

    @Test
    void okWithoutData() {
        Result<Void> r = Result.ok();
        assertThat(r.getCode()).isEqualTo(200);
        assertThat(r.getMsg()).isEqualTo("操作成功");
        assertThat(r.getData()).isNull();
        assertThat(r.getTimestamp()).isPositive();
    }

    @Test
    void okWithData() {
        Result<String> r = Result.ok("hello");
        assertThat(r.getCode()).isEqualTo(200);
        assertThat(r.getData()).isEqualTo("hello");
    }

    @Test
    void failWithErrorCodeUsesDefaultMessage() {
        Result<Void> r = Result.fail(ErrorCode.FORBIDDEN);
        assertThat(r.getCode()).isEqualTo(403);
        assertThat(r.getMsg()).isEqualTo("没有权限执行此操作");
    }

    @Test
    void failWithErrorCodeAndCustomMessage() {
        Result<Void> r = Result.fail(ErrorCode.BAD_REQUEST, "数量必须大于0");
        assertThat(r.getCode()).isEqualTo(400);
        assertThat(r.getMsg()).isEqualTo("数量必须大于0");
    }

    @Test
    void failWithIntCodeAndMessage() {
        Result<Void> r = Result.fail(409, "请勿重复提交");
        assertThat(r.getCode()).isEqualTo(409);
        assertThat(r.getMsg()).isEqualTo("请勿重复提交");
    }

    @Test
    void pageResultOfCarriesFields() {
        PageResult<String> p = PageResult.of(java.util.List.of("a", "b"), 12, 2, 10);
        assertThat(p.getList()).containsExactly("a", "b");
        assertThat(p.getTotal()).isEqualTo(12);
        assertThat(p.getPageNum()).isEqualTo(2);
        assertThat(p.getPageSize()).isEqualTo(10);
    }
}
