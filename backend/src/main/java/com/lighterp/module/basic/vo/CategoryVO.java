package com.lighterp.module.basic.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class CategoryVO {

    private Long id;
    private Long parentId;
    private String name;
    private Integer sort;
    private Integer status;
    private List<CategoryVO> children = new ArrayList<>();

    /** 前端树形控件使用的 label */
    public String getLabel() {
        return name;
    }
}
