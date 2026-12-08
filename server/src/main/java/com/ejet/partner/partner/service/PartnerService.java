package com.ejet.partner.partner.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.CryptoService;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.ledger.entity.PartnerBalance;
import com.ejet.partner.ledger.mapper.PartnerBalanceMapper;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.entity.PartnerPayee;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.partner.mapper.PartnerPayeeMapper;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.entity.SysUser;
import com.ejet.partner.system.mapper.SysUserMapper;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PartnerService {
    private final SysUserMapper userMapper;
    private final PartnerMapper partnerMapper;
    private final PartnerPayeeMapper payeeMapper;
    private final PartnerBalanceMapper balanceMapper;
    private final PasswordEncoder passwordEncoder;
    private final CryptoService cryptoService;
    private final AuditService auditService;

    @Transactional
    public Partner createPartner(String username, String password, String displayName, String code, String type) {
        return createPartner(username, password, displayName, code, type, "NORMAL", false, "ACTIVE", null);
    }

    @Transactional
    public Partner createPartner(String username, String password, String displayName, String code, String type,
                                 String rankCode, Boolean riskFrozen, String status, Long referrerPartnerId) {
        if (password == null || password.length() < 8) {
            throw BizException.badRequest("初始密码长度不能少于 8 位");
        }
        Long actorId = SecurityUtils.currentUserId();
        String finalStatus = (status == null || status.isBlank()) ? "ACTIVE" : status.trim();
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(displayName);
        user.setStatus("ACTIVE".equals(finalStatus) ? "ACTIVE" : "DISABLED");
        user.setFailedLoginAttempts(0);
        user.setCreatedBy(actorId);
        userMapper.insert(user);

        Long partnerRoleId = userMapper.findRoleIdByKey("partner");
        userMapper.assignRole(user.getId(), partnerRoleId);

        Partner p = new Partner();
        p.setUserId(user.getId());
        p.setCode(code);
        p.setDisplayName(displayName);
        p.setType(type == null || type.isBlank() ? "INDIVIDUAL" : type.trim());
        p.setRankCode(rankCode == null || rankCode.isBlank() ? "NORMAL" : rankCode.trim());
        p.setStatus(finalStatus);
        p.setRiskFrozen(Boolean.TRUE.equals(riskFrozen));
        if (referrerPartnerId != null && referrerPartnerId > 0) {
            p.setReferrerPartnerId(referrerPartnerId);
            p.setMentorValidUntil(LocalDateTime.now(ZoneOffset.UTC).plusMonths(12));
        }
        p.setApprovedAt(LocalDateTime.now(ZoneOffset.UTC));
        p.setCreatedBy(actorId);
        partnerMapper.insert(p);

        PartnerBalance bal = new PartnerBalance();
        bal.setPartnerId(p.getId());
        bal.setPending(MoneyUtils.ZERO);
        bal.setAvailable(MoneyUtils.ZERO);
        bal.setFrozen(MoneyUtils.ZERO);
        bal.setPaid(MoneyUtils.ZERO);
        bal.setRecovery(MoneyUtils.ZERO);
        bal.setDeduction(MoneyUtils.ZERO);
        bal.setCreatedBy(actorId);
        balanceMapper.insert(bal);

        auditService.record("PARTNER_CREATE", "partner", p.getId(), null,
                Map.of("code", code, "displayName", displayName, "type", p.getType(), "rankCode", p.getRankCode()), "新建渠道伙伴");
        return p;
    }

    @Transactional
    public Partner updatePartnerStatus(Long partnerId, String status, String reason) {
        Partner p = partnerMapper.selectById(partnerId);
        if (p == null) {
            throw BizException.notFound("伙伴不存在");
        }
        String before = p.getStatus();
        p.setStatus(status);
        partnerMapper.updateById(p);

        SysUser user = userMapper.selectById(p.getUserId());
        if (user != null) {
            user.setStatus("ACTIVE".equals(status) ? "ACTIVE" : "DISABLED");
            userMapper.updateById(user);
        }

        if (!"ACTIVE".equals(status)) {
            // Immediately revoke all active sessions for disabled partner (ACL-05)
            StpUtil.logout(p.getUserId());
        }

        auditService.record("PARTNER_STATUS_CHANGE", "partner", partnerId,
                Map.of("status", before), Map.of("status", status), reason);
        return p;
    }

    public List<Partner> listAll() {
        return partnerMapper.selectList(new LambdaQueryWrapper<Partner>().orderByDesc(Partner::getId));
    }

    public Partner getById(Long partnerId) {
        Partner p = partnerMapper.selectById(partnerId);
        if (p == null) {
            throw BizException.notFound("伙伴不存在");
        }
        return p;
    }

    public String getUsername(Long userId) {
        if (userId == null) return null;
        SysUser u = userMapper.selectById(userId);
        return u != null ? u.getUsername() : null;
    }

    public List<Partner> listDirectMentees(Long partnerId) {
        return partnerMapper.selectList(
                new LambdaQueryWrapper<Partner>().eq(Partner::getReferrerPartnerId, partnerId).orderByDesc(Partner::getId));
    }

    @Transactional
    public Partner updatePartner(Long partnerId, String code, String displayName, String type,
                                 String rankCode, Boolean riskFrozen, String status, String newPassword,
                                 Long referrerPartnerId) {
        Partner p = getById(partnerId);
        Map<String, Object> before = Map.of(
                "code", p.getCode() == null ? "" : p.getCode(),
                "displayName", p.getDisplayName() == null ? "" : p.getDisplayName(),
                "type", p.getType() == null ? "" : p.getType(),
                "rankCode", p.getRankCode() == null ? "BRONZE" : p.getRankCode(),
                "riskFrozen", Boolean.TRUE.equals(p.getRiskFrozen()),
                "status", p.getStatus() == null ? "" : p.getStatus()
        );

        if (code != null && !code.isBlank() && !code.trim().equals(p.getCode())) {
            Long dup = partnerMapper.selectCount(
                    new LambdaQueryWrapper<Partner>().eq(Partner::getCode, code.trim()).ne(Partner::getId, partnerId));
            if (dup != null && dup > 0) {
                throw BizException.conflict("伙伴编码已存在");
            }
            p.setCode(code.trim());
        }
        if (displayName != null && !displayName.isBlank()) {
            p.setDisplayName(displayName.trim());
        }
        if (type != null && !type.isBlank()) {
            p.setType(type.trim());
        }
        if (rankCode != null && !rankCode.isBlank()) {
            p.setRankCode(rankCode.trim());
        }
        if (riskFrozen != null) {
            p.setRiskFrozen(riskFrozen);
        }
        if (referrerPartnerId != null) {
            if (referrerPartnerId.equals(partnerId)) {
                throw BizException.badRequest("不能将自己设为一级引荐人");
            }
            if (referrerPartnerId > 0) {
                p.setReferrerPartnerId(referrerPartnerId);
                if (p.getMentorValidUntil() == null) {
                    p.setMentorValidUntil(LocalDateTime.now(ZoneOffset.UTC).plusMonths(12));
                }
            }
        }
        boolean statusChangedToDisabled = false;
        if (status != null && !status.isBlank()) {
            p.setStatus(status.trim());
            statusChangedToDisabled = !"ACTIVE".equals(p.getStatus());
        }
        partnerMapper.updateById(p);

        SysUser user = userMapper.selectById(p.getUserId());
        if (user != null) {
            boolean userDirty = false;
            if (displayName != null && !displayName.isBlank()) {
                user.setDisplayName(displayName.trim());
                userDirty = true;
            }
            if (status != null && !status.isBlank()) {
                user.setStatus("ACTIVE".equals(p.getStatus()) ? "ACTIVE" : "DISABLED");
                userDirty = true;
            }
            if (newPassword != null && !newPassword.isBlank()) {
                if (newPassword.length() < 8) {
                    throw BizException.badRequest("重置密码长度不能少于 8 位");
                }
                user.setPasswordHash(passwordEncoder.encode(newPassword));
                userDirty = true;
            }
            if (userDirty) {
                userMapper.updateById(user);
            }
        }
        if (statusChangedToDisabled) {
            StpUtil.logout(p.getUserId());
        }

        auditService.record("PARTNER_UPDATE", "partner", partnerId, before,
                Map.of(
                        "code", p.getCode(),
                        "displayName", p.getDisplayName(),
                        "type", p.getType(),
                        "rankCode", p.getRankCode() == null ? "BRONZE" : p.getRankCode(),
                        "riskFrozen", Boolean.TRUE.equals(p.getRiskFrozen()),
                        "status", p.getStatus()
                ), "编辑渠道伙伴信息");
        return p;
    }

    @Transactional
    public PartnerPayee addPayee(Long partnerId, String holder, String rawAccount, String bank, boolean autoVerify) {
        if (rawAccount == null || rawAccount.trim().length() < 8) {
            throw BizException.badRequest("收款账号格式不正确");
        }
        Long actorId = SecurityUtils.currentUserId();
        PartnerPayee payee = new PartnerPayee();
        payee.setPartnerId(partnerId);
        payee.setHolder(holder);
        payee.setEncryptedAccount(cryptoService.encrypt(rawAccount.trim()));
        payee.setAccountMasked(cryptoService.maskBankAccount(rawAccount.trim()));
        payee.setBank(bank);
        payee.setStatus(autoVerify ? "VERIFIED" : "PENDING");
        if (autoVerify) {
            payee.setVerifiedAt(LocalDateTime.now(ZoneOffset.UTC));
            payee.setVerifiedBy(actorId);
        }
        payee.setCreatedBy(actorId);
        payeeMapper.insert(payee);

        auditService.record("PAYEE_ADD", "partner_payee", payee.getId(), null,
                Map.of("partnerId", partnerId, "holder", holder, "bank", bank, "masked", payee.getAccountMasked()),
                "新增收款账户");
        return payee;
    }

    @Transactional
    public PartnerPayee verifyPayee(Long payeeId, boolean approve, String reason) {
        PartnerPayee payee = payeeMapper.selectById(payeeId);
        if (payee == null) {
            throw BizException.notFound("收款账户不存在");
        }
        payee.setStatus(approve ? "VERIFIED" : "REJECTED");
        payee.setVerifiedAt(LocalDateTime.now(ZoneOffset.UTC));
        payee.setVerifiedBy(SecurityUtils.currentUserId());
        payeeMapper.updateById(payee);

        auditService.record("PAYEE_VERIFY", "partner_payee", payeeId, null,
                Map.of("status", payee.getStatus()), reason);
        return payee;
    }

    public List<PartnerPayee> listPayeesForPartner(Long partnerId) {
        List<PartnerPayee> list = payeeMapper.selectList(
                new LambdaQueryWrapper<PartnerPayee>().eq(PartnerPayee::getPartnerId, partnerId).orderByDesc(PartnerPayee::getId));
        list.forEach(p -> p.setEncryptedAccount(null));
        return list;
    }
}
