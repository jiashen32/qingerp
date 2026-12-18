package com.lighterp.module.basic;

import com.lighterp.common.CacheKeys;
import com.lighterp.security.UploadProperties;
import com.lighterp.support.BaseIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 文件上传集成测试：魔数校验、扩展名、大小、路径穿越防护。
 */
@Transactional
class FileUploadIT extends BaseIntegrationTest {

    @Autowired
    UploadProperties uploadProperties;

    @AfterEach
    void cleanRedis() {
        redisService.deleteQuietly(CacheKeys.loginFail("admin"), CacheKeys.loginFail("sales"), CacheKeys.loginRate("127.0.0.1"));
        redisService.template().delete(redisService.template().keys(CacheKeys.PREFIX + "repeat:*"));
    }

    private String admin() throws Exception {
        return login("admin", "admin123");
    }

    /** 最小合法 PNG 文件头（8 字节签名 + 占位） */
    private byte[] pngBytes() {
        byte[] b = new byte[32];
        b[0] = (byte) 0x89;
        b[1] = 0x50;
        b[2] = 0x4E;
        b[3] = 0x47;
        b[4] = 0x0D;
        b[5] = 0x0A;
        b[6] = 0x1A;
        b[7] = 0x0A;
        return b;
    }

    @Test
    void uploadValidPngStoresFileAndReturnsUrl() throws Exception {
        String token = admin();
        MockMultipartFile file = new MockMultipartFile("file", "pic.png", "image/png", pngBytes());
        MvcResult r = mockMvc.perform(multipart("/api/basic/files/upload").file(file).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.startsWith("/uploads/")))
                .andExpect(jsonPath("$.data.url").value(org.hamcrest.Matchers.endsWith(".png")))
                .andReturn();
        String url = json(r).path("data").path("url").asText();
        String relative = url.substring("/uploads/".length());
        Path stored = Paths.get(uploadProperties.getDir()).resolve(relative);
        assertThat(Files.exists(stored)).isTrue();
        assertThat(Files.size(stored)).isEqualTo(32);
        // 文件名随机（UUID 32 位 hex）
        String fileName = stored.getFileName().toString();
        assertThat(fileName).matches("[0-9a-f]{32}\\.png");
    }

    @Test
    void fakePngRejectedByMagicBytes() throws Exception {
        String token = admin();
        MockMultipartFile fake = new MockMultipartFile("file", "fake.png", "image/png", "this is not an image".getBytes());
        mockMvc.perform(multipart("/api/basic/files/upload").file(fake).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("文件内容不是有效的图片"));
    }

    @Test
    void exeAndWrongContentTypeRejected() throws Exception {
        String token = admin();
        MockMultipartFile exe = new MockMultipartFile("file", "evil.exe", "application/octet-stream", pngBytes());
        mockMvc.perform(multipart("/api/basic/files/upload").file(exe).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("仅支持 jpg/png/gif/webp 图片"));
        // 扩展名合法但 Content-Type 不是图片
        MockMultipartFile badType = new MockMultipartFile("file", "a.png", "text/plain", pngBytes());
        mockMvc.perform(multipart("/api/basic/files/upload").file(badType).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fileLargerThan2MbRejected() throws Exception {
        String token = admin();
        byte[] big = new byte[2 * 1024 * 1024 + 1];
        System.arraycopy(pngBytes(), 0, big, 0, 8);
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", big);
        mockMvc.perform(multipart("/api/basic/files/upload").file(file).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("图片大小不能超过 2MB"));
    }

    @Test
    void pathTraversalFilenameIsNormalizedIntoDateDir() throws Exception {
        String token = admin();
        MockMultipartFile file = new MockMultipartFile("file", "../../a.png", "image/png", pngBytes());
        MvcResult r = mockMvc.perform(multipart("/api/basic/files/upload").file(file).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        String url = json(r).path("data").path("url").asText();
        String relative = url.substring("/uploads/".length());
        // 保存在日期目录下，文件名是随机 UUID，不包含 ..
        assertThat(relative).matches("\\d{8}/[0-9a-f]{32}\\.png");
        Path base = Paths.get(uploadProperties.getDir()).toAbsolutePath().normalize();
        Path stored = base.resolve(relative).normalize();
        assertThat(stored.startsWith(base)).isTrue();
        assertThat(Files.exists(stored)).isTrue();
    }

    @Test
    void uploadRequiresPermission() throws Exception {
        String sales = login("sales", "123456");
        MockMultipartFile file = new MockMultipartFile("file", "pic.png", "image/png", pngBytes());
        mockMvc.perform(multipart("/api/basic/files/upload").file(file).header("Authorization", bearer(sales)))
                .andExpect(status().isForbidden());
    }
}
