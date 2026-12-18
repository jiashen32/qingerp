package com.lighterp.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StrUtilsTest {

    @Test
    void likeEscapesWildcardsAndBackslash() {
        assertThat(StrUtils.like("50%_a\\b")).isEqualTo("%50\\%\\_a\\\\b%");
    }

    @Test
    void likeNullAndBlankReturnNull() {
        assertThat(StrUtils.like(null)).isNull();
        assertThat(StrUtils.like("   ")).isNull();
    }

    @Test
    void likePlainText() {
        assertThat(StrUtils.like("可乐")).isEqualTo("%可乐%");
    }

    @Test
    void isBlankAndIsNotBlank() {
        assertThat(StrUtils.isBlank(null)).isTrue();
        assertThat(StrUtils.isBlank("  ")).isTrue();
        assertThat(StrUtils.isBlank("a")).isFalse();
        assertThat(StrUtils.isNotBlank("a")).isTrue();
    }

    @Test
    void maskPassword() {
        assertThat(StrUtils.maskPassword("{\"username\":\"a\",\"password\":\"secret\"}"))
                .isEqualTo("{\"username\":\"a\",\"password\":\"******\"}");
        assertThat(StrUtils.maskPassword("{\"oldPassword\":\"x\",\"newPassword\":\"y\"}"))
                .doesNotContain("x").doesNotContain("y");
    }
}
