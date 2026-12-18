package com.lighterp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@MapperScan("com.lighterp.module.**.mapper")
@ConfigurationPropertiesScan
public class LightErpApplication {
    public static void main(String[] args) {
        SpringApplication.run(LightErpApplication.class, args);
    }
}
