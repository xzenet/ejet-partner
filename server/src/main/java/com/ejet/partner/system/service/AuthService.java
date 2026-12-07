package com.ejet.partner.system.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.security.LoginUser;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.entity.SysUser;
import com.ejet.partner.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_MINUTES = 15;

    private final SysUserMapper userMapper;
    private final PartnerMapper partnerMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public Map<String, Object> login(String username, String password) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
        if (user == null) {
            throw BizException.unauthorized("用户名或密码错误");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw BizException.forbidden("账号因连续失败已临时锁定，请稍后再试");
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw BizException.forbidden("账号已被禁用");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            int attempts = (user.getFailedLoginAttempts() == null ? 0 : user.getFailedLoginAttempts()) + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(now.plusMinutes(LOCK_MINUTES));
            }
            userMapper.updateById(user);
            throw BizException.unauthorized("用户名或密码错误");
        }

        List<String> roles = userMapper.findRoleKeysByUserId(user.getId());
        List<String> perms = userMapper.findPermsByUserId(user.getId());
        Long partnerId = null;
        if (roles.contains("partner")) {
            Partner partner = partnerMapper.selectOne(new LambdaQueryWrapper<Partner>().eq(Partner::getUserId, user.getId()));
            if (partner == null || !"ACTIVE".equals(partner.getStatus())) {
                throw BizException.forbidden("渠道伙伴账号未启用或已停用");
            }
            partnerId = partner.getId();
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(now);
        userMapper.updateById(user);

        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getDisplayName(), partnerId, roles, perms);
        StpUtil.login(user.getId());
        StpUtil.getSession().set(SecurityUtils.SESSION_USER_KEY, loginUser);

        auditService.recordAs(user.getId(), roles.isEmpty() ? "unknown" : roles.get(0),
                "AUTH_LOGIN", "sys_user", user.getId(), null, Map.of("username", user.getUsername()), "登录成功");

        return Map.of(
                "token", StpUtil.getTokenValue(),
                "user", loginUser
        );
    }

    public void logout() {
        if (StpUtil.isLogin()) {
            LoginUser u = SecurityUtils.currentUser();
            auditService.record("AUTH_LOGOUT", "sys_user", u.getUserId(), null, null, "主动注销");
            StpUtil.logout();
        }
    }

    public void changePassword(String oldPassword, String newPassword) {
        if (newPassword == null || newPassword.length() < 8) {
            throw BizException.badRequest("新密码长度不能少于 8 位");
        }
        LoginUser u = SecurityUtils.currentUser();
        SysUser user = userMapper.selectById(u.getUserId());
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw BizException.badRequest("原密码不正确");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
        auditService.record("AUTH_PASSWORD_CHANGE", "sys_user", u.getUserId(), null, null, "修改密码");
    }
}
