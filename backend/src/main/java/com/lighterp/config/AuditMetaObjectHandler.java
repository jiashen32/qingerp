package com.lighterp.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.lighterp.common.SecurityUtils;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 审计字段自动填充：createTime/updateTime/createBy/updateBy。
 */
@Component
public class AuditMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
        Long uid = SecurityUtils.getUserId();
        if (uid != null) {
            strictInsertFill(metaObject, "createBy", Long.class, uid);
            strictInsertFill(metaObject, "updateBy", Long.class, uid);
        }
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        setFieldValByName("updateTime", LocalDateTime.now(), metaObject);
        Long uid = SecurityUtils.getUserId();
        if (uid != null) {
            setFieldValByName("updateBy", uid, metaObject);
        }
    }
}
