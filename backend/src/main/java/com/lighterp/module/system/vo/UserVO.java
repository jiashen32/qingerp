package com.lighterp.module.system.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String phone;
    private String email;
    private Integer status;
    private String remark;
    private Boolean hasOpenid;
    private LocalDateTime lastLoginTime;
    private LocalDateTime createTime;
    private List<String> roleCodes;
    private List<String> roleNames;
    private List<Long> roleIds;
}
