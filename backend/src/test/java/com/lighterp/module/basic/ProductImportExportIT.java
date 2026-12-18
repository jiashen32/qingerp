package com.lighterp.module.basic;

import com.alibaba.excel.EasyExcel;
import com.fasterxml.jackson.databind.JsonNode;
import com.lighterp.common.CacheKeys;
import com.lighterp.support.BaseIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 商品 Excel 导入导出集成测试。
 */
@Transactional
class ProductImportExportIT extends BaseIntegrationTest {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @AfterEach
    void cleanRedis() {
        redisService.deleteQuietly(CacheKeys.warehouses(), CacheKeys.loginFail("admin"), CacheKeys.loginRate("127.0.0.1"));
        redisService.template().delete(redisService.template().keys(CacheKeys.PREFIX + "repeat:*"));
    }

    private String admin() throws Exception {
        return login("admin", "admin123");
    }

    private byte[] buildXlsx(List<String> header, List<List<Object>> rows) {
        List<List<String>> head = new ArrayList<>();
        for (String h : header) {
            head.add(List.of(h));
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out).head(head).sheet("Sheet1").doWrite(rows);
        return out.toByteArray();
    }

    private List<String> importHeader() {
        return List.of("商品编码*", "商品名称*", "分类名称", "规格", "单位", "条码", "参考进价", "参考售价", "库存下限", "库存上限", "备注");
    }

    @Test
    void importMixedSuccessAndFailure() throws Exception {
        String token = admin();
        // 已存在商品：用于验证「库内编码已存在」
        String exist = objectMapper.writeValueAsString(Map.of("skuNo", "IT-IMP-EXIST", "name", "库内已存在", "purchasePrice", 1,
                "salePrice", 2, "minStock", 0, "maxStock", 0, "status", 1));
        mockMvc.perform(post("/api/basic/products").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(exist)).andExpect(status().isOk());
        List<List<Object>> rows = new ArrayList<>();
        // 成功行 1：新分类自动创建
        rows.add(List.of("IT-IMP-001", "导入商品一", "导入自动分类", "1L", "瓶", "6900000000101", "10.5", "15", "5", "100", "备注1"));
        // 成功行 2
        rows.add(List.of("IT-IMP-002", "导入商品二", "导入自动分类", "2L", "瓶", "6900000000102", "20", "30", "2", "50", ""));
        // 失败行：库内编码已存在 + 名称为空
        rows.add(List.of("IT-IMP-EXIST", "", "导入自动分类", "", "", "", "", "", "", "", ""));
        // 失败行：文件内重复 + 缺编码
        rows.add(List.of("IT-IMP-001", "文件内重复", "", "", "", "", "", "", "", "", ""));
        byte[] xlsx = buildXlsx(importHeader(), rows);
        MockMultipartFile file = new MockMultipartFile("file", "products.xlsx", XLSX, xlsx);

        MvcResult r = mockMvc.perform(multipart("/api/basic/products/import").file(file).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = json(r).path("data");
        assertThat(data.path("successCount").asInt()).isEqualTo(2);
        assertThat(data.path("failCount").asInt()).isEqualTo(2);
        assertThat(data.path("errors").size()).isEqualTo(2);
        assertThat(data.path("errors").get(0).path("row").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(data.path("errors").get(0).path("message").asText())
                .contains("商品编码已存在").contains("商品名称不能为空");
        assertThat(data.path("errors").get(1).path("message").asText()).contains("文件内商品编码重复");
        // 分类自动创建（一级）
        mockMvc.perform(get("/api/basic/products").header("Authorization", bearer(token)).param("keyword", "IT-IMP-001"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].categoryName").value("导入自动分类"))
                .andExpect(jsonPath("$.data.list[0].purchasePrice").value(10.5));
        // 同名分类只建一次
        mockMvc.perform(get("/api/basic/categories/tree").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.name == '导入自动分类')]").isArray());
    }

    @Test
    void importRejectsEmptyAndNonExcel() throws Exception {
        String token = admin();
        MockMultipartFile txt = new MockMultipartFile("file", "a.txt", MediaType.TEXT_PLAIN_VALUE, "hello".getBytes());
        mockMvc.perform(multipart("/api/basic/products/import").file(txt).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
        // 仅表头无数据行
        byte[] empty = buildXlsx(importHeader(), List.of());
        MockMultipartFile f2 = new MockMultipartFile("file", "empty.xlsx", XLSX, empty);
        mockMvc.perform(multipart("/api/basic/products/import").file(f2).header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("导入文件为空，请使用模板填写数据"));
    }

    @Test
    void importRejectsNegativeAndDuplicateInFile() throws Exception {
        String token = admin();
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("IT-IMP-NEG", "负价商品", "", "", "", "", "-1", "10", "0", "0", ""));
        rows.add(List.of("IT-IMP-DUP", "重复一", "", "", "", "", "1", "2", "0", "0", ""));
        rows.add(List.of("IT-IMP-DUP", "重复二", "", "", "", "", "1", "2", "0", "0", ""));
        byte[] xlsx = buildXlsx(importHeader(), rows);
        MockMultipartFile file = new MockMultipartFile("file", "bad.xlsx", XLSX, xlsx);
        MvcResult r = mockMvc.perform(multipart("/api/basic/products/import").file(file).header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = json(r).path("data");
        assertThat(data.path("successCount").asInt()).isEqualTo(1);
        assertThat(data.path("failCount").asInt()).isEqualTo(2);
        String all = data.path("errors").toString();
        assertThat(all).contains("不能为负数").contains("文件内商品编码重复");
    }

    @Test
    void exportReturnsXlsxReadableBack() throws Exception {
        String token = admin();
        // 先准备 2 条商品
        String p1 = objectMapper.writeValueAsString(Map.of("skuNo", "IT-EXP-001", "name", "导出商品一", "purchasePrice", 1,
                "salePrice", 2, "minStock", 0, "maxStock", 0, "status", 1));
        mockMvc.perform(post("/api/basic/products").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(p1)).andExpect(status().isOk());
        String p2 = objectMapper.writeValueAsString(Map.of("skuNo", "IT-EXP-002", "name", "导出商品二", "purchasePrice", 3,
                "salePrice", 4, "minStock", 0, "maxStock", 0, "status", 1));
        mockMvc.perform(post("/api/basic/products").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(p2)).andExpect(status().isOk());

        MvcResult r = mockMvc.perform(get("/api/basic/products/export").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        assertThat(r.getResponse().getContentType()).contains(XLSX);
        byte[] bytes = r.getResponse().getContentAsByteArray();
        assertThat(bytes.length).isGreaterThan(0);
        // 读回校验
        List<Map<Integer, String>> back = new ArrayList<>();
        EasyExcel.read(new ByteArrayInputStream(bytes), new com.alibaba.excel.event.AnalysisEventListener<Map<Integer, String>>() {
            @Override
            public void invoke(Map<Integer, String> data, com.alibaba.excel.context.AnalysisContext ctx) {
                back.add(data);
            }

            @Override
            public void doAfterAllAnalysed(com.alibaba.excel.context.AnalysisContext ctx) {
            }
        }).sheet().doRead();
        // EasyExcel 读回：默认首行为表头（不回调 invoke），其后为数据行
        assertThat(back.size()).isEqualTo(2);
        assertThat(back.get(0).get(0)).isEqualTo("IT-EXP-001");
        assertThat(back.get(1).get(0)).isEqualTo("IT-EXP-002");
        // 表头校验：重新以无表头方式读第一行
        List<Map<Integer, String>> all = new ArrayList<>();
        EasyExcel.read(new ByteArrayInputStream(bytes), new com.alibaba.excel.event.AnalysisEventListener<Map<Integer, String>>() {
            @Override
            public void invoke(Map<Integer, String> data, com.alibaba.excel.context.AnalysisContext ctx) {
                all.add(data);
            }

            @Override
            public void doAfterAllAnalysed(com.alibaba.excel.context.AnalysisContext ctx) {
            }
        }).sheet().headRowNumber(0).doRead();
        assertThat(all.size()).isEqualTo(3);
        assertThat(all.get(0).get(0)).isEqualTo("商品编码");
    }

    @Test
    void importRequiresImportPermission() throws Exception {
        String sales = login("sales", "123456");
        byte[] xlsx = buildXlsx(importHeader(), List.of(List.of("IT-IMP-P", "无权限", "", "", "", "", "", "", "", "", "")));
        MockMultipartFile file = new MockMultipartFile("file", "p.xlsx", XLSX, xlsx);
        mockMvc.perform(multipart("/api/basic/products/import").file(file).header("Authorization", bearer(sales)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/basic/products/export").header("Authorization", bearer(sales)))
                .andExpect(status().isForbidden());
    }
}
