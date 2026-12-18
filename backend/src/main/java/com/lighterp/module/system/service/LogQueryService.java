package com.lighterp.module.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lighterp.common.PageResult;
import com.lighterp.common.PageUtil;
import com.lighterp.common.StrUtils;
import com.lighterp.module.system.dto.LogQuery;
import com.lighterp.module.system.entity.SysLoginLog;
import com.lighterp.module.system.entity.SysOperLog;
import com.lighterp.module.system.mapper.SysLoginLogMapper;
import com.lighterp.module.system.mapper.SysOperLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

/**
 * 日志查询服务：操作日志、登录日志。
 */
@Service
@RequiredArgsConstructor
public class LogQueryService {

    private final SysOperLogMapper operLogMapper;
    private final SysLoginLogMapper loginLogMapper;

    public PageResult<SysOperLog> operLogs(LogQuery q) {
        LambdaQueryWrapper<SysOperLog> w = new LambdaQueryWrapper<>();
        String title = StrUtils.like(q.getTitle());
        if (title != null) {
            w.apply("title LIKE {0}", title);
        }
        String name = StrUtils.like(q.getOperName());
        if (name != null) {
            w.apply("oper_name LIKE {0}", name);
        }
        if (q.getStatus() != null) {
            w.eq(SysOperLog::getStatus, q.getStatus());
        }
        LocalDateTime begin = parseDate(q.getBeginDate(), false);
        LocalDateTime end = parseDate(q.getEndDate(), true);
        if (begin != null) {
            w.ge(SysOperLog::getOperTime, begin);
        }
        if (end != null) {
            w.le(SysOperLog::getOperTime, end);
        }
        w.orderByDesc(SysOperLog::getOperTime).orderByDesc(SysOperLog::getId);
        Page<SysOperLog> p = operLogMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        return PageResult.of(p);
    }

    public void clearOperLogs() {
        operLogMapper.delete(new LambdaQueryWrapper<>());
    }

    public PageResult<SysLoginLog> loginLogs(LogQuery q) {
        LambdaQueryWrapper<SysLoginLog> w = new LambdaQueryWrapper<>();
        String name = StrUtils.like(q.getUsername());
        if (name != null) {
            w.apply("username LIKE {0}", name);
        }
        if (q.getStatus() != null) {
            w.eq(SysLoginLog::getStatus, q.getStatus());
        }
        LocalDateTime begin = parseDate(q.getBeginDate(), false);
        LocalDateTime end = parseDate(q.getEndDate(), true);
        if (begin != null) {
            w.ge(SysLoginLog::getLoginTime, begin);
        }
        if (end != null) {
            w.le(SysLoginLog::getLoginTime, end);
        }
        w.orderByDesc(SysLoginLog::getLoginTime).orderByDesc(SysLoginLog::getId);
        Page<SysLoginLog> p = loginLogMapper.selectPage(PageUtil.of(q.getPageNum(), q.getPageSize()), w);
        return PageResult.of(p);
    }

    private LocalDateTime parseDate(String s, boolean endOfDay) {
        if (StrUtils.isBlank(s)) {
            return null;
        }
        try {
            LocalDate d = LocalDate.parse(s.trim());
            return endOfDay ? d.atTime(LocalTime.MAX) : d.atStartOfDay();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
