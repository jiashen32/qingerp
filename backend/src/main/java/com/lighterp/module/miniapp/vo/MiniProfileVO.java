package com.lighterp.module.miniapp.vo;

import com.lighterp.module.basic.vo.OptionVO;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * 小程序个人信息（GET /api/mini/profile）：用户、角色、权限与默认仓库。
 */
@Getter
@Setter
public class MiniProfileVO {

    /** 用户基础信息 */
    private UserInfo user;
    /** 角色编码列表（如 WAREHOUSE） */
    private List<String> roleCodes = new ArrayList<>();
    /** 与 roleCodes 相同，兼容不同端字段读取 */
    private List<String> roles = new ArrayList<>();
    /** 权限码列表 */
    private List<String> perms = new ArrayList<>();
    /** 默认仓库 ID */
    private Long warehouseDefaultId;
    /** 默认仓库（含编码、名称） */
    private OptionVO warehouseDefault;

    /**
     * 用户基础信息（不含密码等敏感字段）。
     */
    @Getter
    @Setter
    public static class UserInfo {
        private Long id;
        private String username;
        private String nickname;
        private String avatar;
        private String phone;
    }
}
