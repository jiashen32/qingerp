package com.lighterp.module.report.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * 应收/应付查询参数：type = customer（应收）| supplier（应付）。
 */
@Getter
@Setter
public class ReceivableQuery {

    /** customer / supplier */
    private String type;
    private String keyword;
}
