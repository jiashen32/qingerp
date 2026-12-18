package com.lighterp.module.system.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CaptchaVO {

    private String uuid;
    /** data:image/png;base64,... */
    private String img;
}
