package com.lighterp.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 用户新增/修改请求。
 */
@Getter
@Setter
public class UserSaveRequest {

    /** 仅新增时生效 */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 50, message = "用户名长度须为 2-50 位")
    private String username;

    /** 仅新增时必填；修改时忽略（改密走 resetPassword / 个人中心） */
    @Size(min = 6, max = 20, message = "密码长度须为 6-20 位")
    private String password;

    @NotBlank(message = "昵称不能为空")
    @Size(max = 50, message = "昵称长度不能超过 50")
    private String nickname;

    @Size(max = 20, message = "手机号长度不能超过 20")
    private String phone;

    @Size(max = 100, message = "邮箱长度不能超过 100")
    private String email;

    private Integer status;
    private String remark;
    private List<Long> roleIds;
}
