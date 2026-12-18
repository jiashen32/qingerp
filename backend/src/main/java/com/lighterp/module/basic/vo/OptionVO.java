package com.lighterp.module.basic.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 通用下拉选项：id + code + name（仓库额外带 isDefault）。
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OptionVO {

    private Long id;
    private String code;
    private String name;
    private Integer isDefault;

    public OptionVO(Long id, String code, String name) {
        this.id = id;
        this.code = code;
        this.name = name;
    }
}
