package com.lighterp.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger 文档配置（仅 dev 有效，prod/test 通过 springdoc.*.enabled=false 关闭）。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI lightErpOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("轻舟进销存 LightERP API")
                        .description("SpringBoot + Vue + 微信小程序的轻量级进销存 ERP 接口文档")
                        .version("1.0.0")
                        .contact(new Contact().name("LightERP")))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
