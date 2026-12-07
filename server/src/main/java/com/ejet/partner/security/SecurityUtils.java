package com.ejet.partner.security;

import cn.dev33.satoken.stp.StpUtil;
import com.ejet.partner.common.BizException;

import java.util.List;

public final class SecurityUtils {
    public static final String SESSION_USER_KEY = "loginUser";

    private SecurityUtils() {}

    public static LoginUser currentUser() {
        StpUtil.checkLogin();
        LoginUser user = (LoginUser) StpUtil.getSession().get(SESSION_USER_KEY);
        if (user == null) {
            throw BizException.unauthorized("会话已失效，请重新登录");
        }
        return user;
    }

    public static Long currentUserId() {
        return currentUser().getUserId();
    }

    public static String primaryRole() {
        List<String> roles = currentUser().getRoles();
        return (roles == null || roles.isEmpty()) ? "unknown" : roles.get(0);
    }

    /**
     * Strictly resolves partner_id from server-side authenticated session.
     * Never trust any client-supplied partnerId parameter.
     */
    public static Long requirePartnerId() {
        LoginUser user = currentUser();
        if (user.getPartnerId() == null) {
            throw BizException.forbidden("当前账号非渠道业务员身份");
        }
        return user.getPartnerId();
    }

    public static boolean hasPermission(String perm) {
        LoginUser user = currentUser();
        return user.getPermissions() != null && user.getPermissions().contains(perm);
    }

    public static boolean isPartner() {
        LoginUser user = currentUser();
        return user.getRoles() != null && user.getRoles().contains("partner");
    }

    public static void checkPermission(String perm) {
        if (!hasPermission(perm)) {
            throw BizException.forbidden("无操作权限: " + perm);
        }
    }
}
