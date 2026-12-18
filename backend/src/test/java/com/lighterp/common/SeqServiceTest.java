package com.lighterp.common;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SeqServiceTest {

    private static final String DAY = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);

    @Test
    void parseTailExtractsSequenceFromMatchingDay() {
        assertThat(SeqService.parseTail("CG" + DAY + "0007", "CG" + DAY)).isEqualTo(7);
        assertThat(SeqService.parseTail(null, "CG" + DAY)).isZero();
        assertThat(SeqService.parseTail("CG202001010007", "CG" + DAY)).isZero();
        assertThat(SeqService.parseTail("CG" + DAY + "ABCD", "CG" + DAY)).isZero();
        assertThat(SeqService.parseTail("CG" + DAY + "00012", "CG" + DAY)).isEqualTo(12);
    }

    @Test
    void firstCallBackfillsFromDbMax() {
        RedisService redis = mock(RedisService.class);
        when(redis.increment(anyString())).thenReturn(1L);
        SeqService seq = new SeqService(redis);

        String no = seq.nextNo("CG", () -> "CG" + DAY + "0005");

        assertThat(no).isEqualTo("CG" + DAY + "0006");
        verify(redis).set(eq("lighterp:seq:CG:" + DAY), eq("6"), eq(2L), eq(TimeUnit.DAYS));
    }

    @Test
    void firstCallStartsAtOneWhenNoDbMax() {
        RedisService redis = mock(RedisService.class);
        when(redis.increment(anyString())).thenReturn(1L);
        SeqService seq = new SeqService(redis);

        String no = seq.nextNo("CG", () -> null);

        assertThat(no).isEqualTo("CG" + DAY + "0001");
        verify(redis, never()).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));
    }

    @Test
    void subsequentCallUsesIncrementOnly() {
        RedisService redis = mock(RedisService.class);
        when(redis.increment(anyString())).thenReturn(2L);
        SeqService seq = new SeqService(redis);

        String no = seq.nextNo("XS", () -> "XS" + DAY + "0099");

        assertThat(no).isEqualTo("XS" + DAY + "0002");
        verify(redis, never()).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));
    }

    @Test
    void firstCallWithSpacesInPrefixStillWorks() {
        RedisService redis = Mockito.mock(RedisService.class);
        when(redis.increment(anyString())).thenReturn(1L);
        SeqService seq = new SeqService(redis);
        assertThat(seq.nextNo("SK", () -> "SK" + DAY + "0000")).isEqualTo("SK" + DAY + "0001");
    }
}
