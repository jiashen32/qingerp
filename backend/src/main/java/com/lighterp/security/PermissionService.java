package com.lighterp.security;

import com.lighterp.common.SecurityUtils;
import org.springframework.stereotype.Component;

/**
 * 权限判断服务，供 @PreAuthorize("@ss.hasPerm('xxx')") 使用。
 */
@Component("ss")
public class PermissionService {

    /**
     * 是否拥有指定权限：ADMIN 角色恒为 true；否则 perms 集合包含即 true。
     */
    public boolean hasPerm(String perm) {
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null) {
            return false;
        }
        if (user.getRoles() != null && user.getRoles().contains("ADMIN")) {
            return true;
        }
        return user.getPerms() != null && user.getPerms().contains(perm);
    }

    /**
     * 是否拥有任一权限。
     */
    public boolean hasAnyPerm(String... perms) {
        if (perms == null || perms.length == 0) {
            return false;
        }
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null) {
            return false;
        }
        if (user.getRoles() != null && user.getRoles().contains("ADMIN")) {
            return true;
        }
        if (user.getPerms() == null) {
            return false;
        }
        for (String p : perms) {
            if (user.getPerms().contains(p)) {
                return true;
            }
        }
        return false;
    }
}
