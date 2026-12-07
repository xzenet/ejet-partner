package com.ejet.partner.security;

import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class StpInterfaceImpl implements StpInterface {
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        LoginUser u = (LoginUser) StpUtil.getSessionByLoginId(loginId).get(SecurityUtils.SESSION_USER_KEY);
        return u != null && u.getPermissions() != null ? u.getPermissions() : Collections.emptyList();
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        LoginUser u = (LoginUser) StpUtil.getSessionByLoginId(loginId).get(SecurityUtils.SESSION_USER_KEY);
        return u != null && u.getRoles() != null ? u.getRoles() : Collections.emptyList();
    }
}
