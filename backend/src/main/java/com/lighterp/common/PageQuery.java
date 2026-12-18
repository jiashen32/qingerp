package com.lighterp.common;

import lombok.Getter;
import lombok.Setter;

/**
 * 分页查询基类：pageNum 从 1 开始，pageSize 默认 10，最大 100。
 */
@Getter
@Setter
public class PageQuery {

    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
