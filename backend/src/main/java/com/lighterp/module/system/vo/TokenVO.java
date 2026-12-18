package com.lighterp.module.system.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class TokenVO {

    private String token;
    private long expiresIn;
}
