package com.lighterp.module.system.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class MenuVO {

    private Long id;
    private Long parentId;
    private String name;
    private String type;
    private String path;
    private String component;
    private String perms;
    private String icon;
    private Integer sort;
    private Integer visible;
    private Integer status;
    private List<MenuVO> children = new ArrayList<>();

    /** 树形渲染辅助：前端 el-tree / el-table 需要 label */
    public String getLabel() {
        return name;
    }
}
