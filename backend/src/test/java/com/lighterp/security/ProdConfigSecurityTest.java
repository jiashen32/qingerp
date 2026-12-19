package com.lighterp.security;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 生产配置安全基线测试：prod profile 不得沿用开发默认 JWT 密钥，必须由环境变量注入；
 * 微信 mock 关闭、Swagger 关闭。
 */
class ProdConfigSecurityTest {

    private String read(String name) throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(name)) {
            assertThat(in).as("classpath 资源 %s 应存在", name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void prodProfileRequiresJwtSecretFromEnvironmentAndDisablesMockAndSwagger() throws Exception {
        String prod = read("application-prod.yml");
        // 必须是无默认值的环境变量占位符：缺少环境变量时启动失败，而不是静默使用开发密钥
        assertThat(prod).contains("secret: ${LIGHTERP_JWT_SECRET}");
        assertThat(prod).doesNotContain("please-change-in-production");
        assertThat(prod).contains("password: ${LIGHTERP_DB_PASSWORD}");
        assertThat(prod).contains("password: ${LIGHTERP_REDIS_PASSWORD}");
        assertThat(prod).contains("mock: false");
        assertThat(prod).containsPattern("(?s)swagger-ui:\\s+enabled: false");
        assertThat(prod).containsPattern("(?s)api-docs:\\s+enabled: false");
    }
}
