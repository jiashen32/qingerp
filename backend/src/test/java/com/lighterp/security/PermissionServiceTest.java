package com.lighterp.security;

import com.lighterp.common.SecurityUtils;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionServiceTest {

    private final PermissionService service = new PermissionService();

    private LoginUser user(List<String> roles, Set<String> perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setUsername("u");
        u.setRoles(roles);
        u.setPerms(perms);
        return u;
    }

    @Test
    void adminRoleIsAlwaysAllowed() {
        try (MockedStatic<SecurityUtils> ms = Mockito.mockStatic(SecurityUtils.class)) {
            ms.when(SecurityUtils::getLoginUser).thenReturn(user(List.of("ADMIN"), Set.of()));
            assertThat(service.hasPerm("anything:at:all")).isTrue();
            assertThat(service.hasAnyPerm("a", "b")).isTrue();
        }
    }

    @Test
    void normalUserAllowedOnlyByPerm() {
        try (MockedStatic<SecurityUtils> ms = Mockito.mockStatic(SecurityUtils.class)) {
            ms.when(SecurityUtils::getLoginUser).thenReturn(user(List.of("SALES"), Set.of("sales:order:list")));
            assertThat(service.hasPerm("sales:order:list")).isTrue();
            assertThat(service.hasPerm("sales:order:audit")).isFalse();
        }
    }

    @Test
    void anonymousIsDenied() {
        try (MockedStatic<SecurityUtils> ms = Mockito.mockStatic(SecurityUtils.class)) {
            ms.when(SecurityUtils::getLoginUser).thenReturn(null);
            assertThat(service.hasPerm("sales:order:list")).isFalse();
            assertThat(service.hasAnyPerm("a", "b")).isFalse();
        }
    }

    @Test
    void hasAnyPermMatchesWhenOneIsPresent() {
        try (MockedStatic<SecurityUtils> ms = Mockito.mockStatic(SecurityUtils.class)) {
            ms.when(SecurityUtils::getLoginUser).thenReturn(user(List.of("WAREHOUSE"), Set.of("mini:stock:scan")));
            assertThat(service.hasAnyPerm("mini:sale:create", "mini:stock:scan")).isTrue();
            assertThat(service.hasAnyPerm("mini:sale:create", "mini:report:view")).isFalse();
        }
    }

    @Test
    void nullPermsIsSafe() {
        try (MockedStatic<SecurityUtils> ms = Mockito.mockStatic(SecurityUtils.class)) {
            ms.when(SecurityUtils::getLoginUser).thenReturn(user(List.of("X"), null));
            assertThat(service.hasPerm("a")).isFalse();
        }
    }
}
