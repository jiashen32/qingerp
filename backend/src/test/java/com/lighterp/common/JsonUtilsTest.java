package com.lighterp.common;

import com.fasterxml.jackson.core.type.TypeReference;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsonUtilsTest {

    @Test
    void serializesLocalDateTimeAndLocalDate() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", LocalDateTime.of(2026, 12, 18, 10, 30, 5));
        m.put("d", LocalDate.of(2026, 12, 18));
        String json = JsonUtils.toJson(m);
        assertThat(json).contains("\"t\":\"2026-12-18 10:30:05\"").contains("\"d\":\"2026-12-18\"");
    }

    @Test
    void deserializesLocalDateTime() {
        Map<String, Object> m = JsonUtils.fromJson(
                "{\"t\":\"2026-12-18 10:30:05\",\"d\":\"2026-12-18\"}",
                new TypeReference<Map<String, Object>>() { });
        assertThat(m.get("t")).isNotNull();
        LocalDateTime t = JsonUtils.fromJson("{\"t\":\"2026-12-18 10:30:05\"}", Holder.class).getT();
        assertThat(t).isEqualTo(LocalDateTime.of(2026, 12, 18, 10, 30, 5));
    }

    @Test
    void ignoresUnknownProperties() {
        Holder h = JsonUtils.fromJson("{\"a\":1,\"unknown\":\"x\"}", Holder.class);
        assertThat(h.getA()).isEqualTo(1);
    }

    @Test
    void roundTripList() {
        List<Long> ids = List.of(1L, 2L, 3L);
        String json = JsonUtils.toJson(ids);
        List<Long> back = JsonUtils.fromJson(json, new TypeReference<List<Long>>() { });
        assertThat(back).containsExactly(1L, 2L, 3L);
    }

    public static class Holder {
        private int a;
        private LocalDateTime t;

        public int getA() {
            return a;
        }

        public void setA(int a) {
            this.a = a;
        }

        public LocalDateTime getT() {
            return t;
        }

        public void setT(LocalDateTime t) {
            this.t = t;
        }
    }
}
