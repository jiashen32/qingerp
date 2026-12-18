package com.lighterp.module.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MenuSaveRequest {

    @NotNull(message = "上级菜单不能为空")
    private Long parentId;

    @NotBlank(message = "菜单名称不能为空")
    @Size(max = 50, message = "菜单名称长度不能超过 50")
    private String menuName;

    @NotBlank(message = "菜单类型不能为空")
    @Pattern(regexp = "[MCF]", message = "菜单类型只能为 M/C/F")
    private String menuType;

    @Size(max = 200, message = "路由地址长度不能超过 200")
    private String path;

    @Size(max = 200, message = "组件路径长度不能超过 200")
    private String component;

    @Size(max = 100, message = "权限标识长度不能超过 100")
    private String perms;

    private String icon;
    private Integer sort;
    private Integer visible;
    private Integer status;
}
