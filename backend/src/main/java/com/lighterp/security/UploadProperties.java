package com.lighterp.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "lighterp.upload")
public class UploadProperties {

    /** 上传文件存储目录（必须在 F 盘可写路径） */
    private String dir = "F:/2/erp/.cache/uploads";
    /** 静态访问前缀 */
    private String urlPrefix = "/uploads";
    /** 单文件最大字节数（2MB） */
    private long maxSize = 2L * 1024 * 1024;
}
