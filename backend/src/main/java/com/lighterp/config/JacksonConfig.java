package com.lighterp.config;

import com.lighterp.common.JsonUtils;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 全局 Jackson 配置：与 JsonUtils 保持一致的时间格式。
 */
@Configuration
public class JacksonConfig {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        return builder -> {
            builder.simpleDateFormat(JsonUtils.DATE_TIME_PATTERN);
            builder.serializers(new com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer(JsonUtils.DATE_TIME_FMT),
                    new com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer(JsonUtils.DATE_FMT));
            builder.deserializers(new com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer(JsonUtils.DATE_TIME_FMT),
                    new com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer(JsonUtils.DATE_FMT));
            builder.failOnUnknownProperties(false);
        };
    }
}
