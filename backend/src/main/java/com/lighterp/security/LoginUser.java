package com.lighterp.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 登录用户（放入 SecurityContext 的 principal）。
 */
@Getter
@Setter
public class LoginUser implements UserDetails {

    private Long userId;
    private String username;
    private String nickname;
    private String avatar;
    private Integer status;
    private List<String> roles = new ArrayList<>();
    private Set<String> perms;
    /** pc / mini */
    private String client;
    private String jti;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> list = new ArrayList<>();
        if (perms != null) {
            for (String p : perms) {
                list.add(new SimpleGrantedAuthority(p));
            }
        }
        return list;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status != null && status == 1;
    }
}
