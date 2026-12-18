package com.lighterp.module.basic.service;

import com.lighterp.common.BizException;
import com.lighterp.security.UploadProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 图片上传服务：扩展名 + Content-Type + 文件头魔数三重校验；随机文件名；按日期分目录。
 */
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final Set<String> ALLOWED_CONTENT_TYPE = Set.of("image/jpeg", "image/jpg", "image/png", "image/gif", "image/webp");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final UploadProperties props;

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的文件");
        }
        if (file.getSize() > props.getMaxSize()) {
            throw new BizException("图片大小不能超过 2MB");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) {
            ext = original.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BizException("仅支持 jpg/png/gif/webp 图片");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_CONTENT_TYPE.contains(contentType)) {
            throw new BizException("仅支持 jpg/png/gif/webp 图片");
        }
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(12);
        } catch (IOException e) {
            throw new BizException("文件读取失败");
        }
        if (!magicMatches(ext, head)) {
            throw new BizException("文件内容不是有效的图片");
        }
        String day = LocalDate.now().format(DAY_FMT);
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path dir = Paths.get(props.getDir()).toAbsolutePath().normalize().resolve(day);
        try {
            Files.createDirectories(dir);
            Path target = dir.resolve(name).normalize();
            if (!target.startsWith(dir)) {
                throw new BizException("非法的文件名");
            }
            Files.write(target, file.getBytes());
        } catch (IOException e) {
            throw new BizException("文件保存失败");
        }
        return props.getUrlPrefix() + "/" + day + "/" + name;
    }

    private boolean magicMatches(String ext, byte[] h) {
        if (h == null || h.length < 4) {
            return false;
        }
        switch (ext) {
            case "png":
                return (h[0] & 0xFF) == 0x89 && h[1] == 0x50 && h[2] == 0x4E && h[3] == 0x47;
            case "jpg":
            case "jpeg":
                return (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
            case "gif":
                return h[0] == 0x47 && h[1] == 0x49 && h[2] == 0x46 && h[3] == 0x38;
            case "webp":
                return h.length >= 12 && h[0] == 0x52 && h[1] == 0x49 && h[2] == 0x46 && h[3] == 0x46
                        && h[8] == 0x57 && h[9] == 0x45 && h[10] == 0x42 && h[11] == 0x50;
            default:
                return false;
        }
    }
}
