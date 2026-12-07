package com.ejet.partner.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.CryptoService;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.customer.entity.Customer;
import com.ejet.partner.customer.entity.CustomerAssignmentCurrent;
import com.ejet.partner.customer.entity.CustomerAssignmentHistory;
import com.ejet.partner.customer.mapper.CustomerAssignmentCurrentMapper;
import com.ejet.partner.customer.mapper.CustomerAssignmentHistoryMapper;
import com.ejet.partner.customer.mapper.CustomerMapper;
import com.ejet.partner.ledger.entity.PartnerBalance;
import com.ejet.partner.ledger.mapper.PartnerBalanceMapper;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.entity.PartnerPayee;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.partner.mapper.PartnerPayeeMapper;
import com.ejet.partner.product.entity.Product;
import com.ejet.partner.product.entity.ProductAsset;
import com.ejet.partner.product.mapper.ProductAssetMapper;
import com.ejet.partner.product.mapper.ProductMapper;
import com.ejet.partner.sales.entity.CommissionRuleVersion;
import com.ejet.partner.sales.mapper.CommissionRuleVersionMapper;
import com.ejet.partner.system.entity.SysUser;
import com.ejet.partner.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataBootstrapRunner implements CommandLineRunner {
    private final SysUserMapper userMapper;
    private final PartnerMapper partnerMapper;
    private final PartnerPayeeMapper payeeMapper;
    private final PartnerBalanceMapper balanceMapper;
    private final ProductMapper productMapper;
    private final ProductAssetMapper assetMapper;
    private final CommissionRuleVersionMapper ruleMapper;
    private final CustomerMapper customerMapper;
    private final CustomerAssignmentHistoryMapper histMapper;
    private final CustomerAssignmentCurrentMapper curMapper;
    private final PasswordEncoder passwordEncoder;
    private final CryptoService cryptoService;

    @Value("${ejet.bootstrap.init-admin-password:}")
    private String initAdminPassword;

    @Value("${ejet.bootstrap.seed-demo:false}")
    private boolean seedDemo;

    @Override
    public void run(String... args) {
        if (initAdminPassword != null && !initAdminPassword.isBlank()) {
            ensureUser("admin", initAdminPassword, "EJET 平台管理员", "admin");
        }
        if (seedDemo) {
            log.info("[DEMO] Seeding fictional demo accounts, products, rules, and customers...");
            seedDemoEnvironment();
        }
    }

    private void seedDemoEnvironment() {
        ensureUser("admin", "Admin@2026!", "陈总（管理员）", "admin");
        ensureUser("sales1", "Sales@2026!", "林销售（公司销售）", "sales");
        ensureUser("finance1", "Finance@2026!", "赵审核（财务审核）", "finance");
        ensureUser("finance2", "Finance@2026!", "钱出纳（财务付款）", "finance");
        ensureUser("auditor1", "Audit@2026!", "孙审计（只读审计）", "auditor");

        Partner pA = ensureDemoPartner("partner_a", "PartnerA@2026!", "[DEMO] 张明远", "PRT-DEMO-A", "6222021001122334455", "中国工商银行");
        Partner pB = ensureDemoPartner("partner_b", "PartnerB@2026!", "[DEMO] 李思齐", "PRT-DEMO-B", "6228480019988776655", "中国农业银行");

        // Demo Products
        ensureProduct("EJET-XC-001", 1L, "[DEMO] EJET 信创桌面终端 X1", "麒麟OS / 16G / 512G SSD", "台", new BigDecimal("6000.00"), new BigDecimal("4300.00"), "信创,桌面终端");
        ensureProduct("EJET-SRV-002", 2L, "[DEMO] EJET AI 算力服务器 S8", "双路至强 / 8×GPU / 256G", "台", new BigDecimal("180000.00"), new BigDecimal("138000.00"), "服务器,AI算力");
        ensureProduct("EJET-SW-003", 4L, "[DEMO] EJET 智能办公协同平台 V3", "私有化部署 / 100并发许可", "套", new BigDecimal("40000.00"), new BigDecimal("12000.00"), "自研软件,协同");
        ensureProduct("EJET-AI-004", 3L, "[DEMO] EJET 企业级 AI 智能体方案", "本地大模型 + 知识库问答", "套", new BigDecimal("120000.00"), new BigDecimal("52000.00"), "AI智能体,解决方案");

        // Default example commission rules (configurable)
        ensureRule("RULE-CAT-XC", "CATEGORY_DEFAULT", null, 1L, null, new BigDecimal("0.030000"));
        ensureRule("RULE-CAT-SRV", "CATEGORY_DEFAULT", null, 2L, null, new BigDecimal("0.030000"));
        ensureRule("RULE-CAT-AI", "CATEGORY_DEFAULT", null, 3L, null, new BigDecimal("0.100000"));
        ensureRule("RULE-CAT-SW", "CATEGORY_DEFAULT", null, 4L, null, new BigDecimal("0.100000"));
        ensureRule("RULE-PLAT-DEF", "PLATFORM_DEFAULT", null, null, null, new BigDecimal("0.050000"));

        // 2 Fictional customers for Partner A & 2 for Partner B
        ensureDemoCustomer("CUST-DEMO-A1", "[DEMO] 华东智造科技有限公司", "制造业", "上海市", pA.getId());
        ensureDemoCustomer("CUST-DEMO-A2", "[DEMO] 星辰数字政务中心", "政企服务", "杭州市", pA.getId());
        ensureDemoCustomer("CUST-DEMO-B1", "[DEMO] 南方能源集团信息部", "能源电力", "深圳市", pB.getId());
        ensureDemoCustomer("CUST-DEMO-B2", "[DEMO] 启航生物医药研究院", "生物医药", "苏州市", pB.getId());
    }

    public SysUser ensureUser(String username, String rawPassword, String displayName, String roleKey) {
        SysUser u = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
        if (u == null) {
            u = new SysUser();
            u.setUsername(username);
            u.setPasswordHash(passwordEncoder.encode(rawPassword));
            u.setDisplayName(displayName);
            u.setStatus("ACTIVE");
            u.setFailedLoginAttempts(0);
            userMapper.insert(u);
            Long roleId = userMapper.findRoleIdByKey(roleKey);
            if (roleId != null) userMapper.assignRole(u.getId(), roleId);
        }
        return u;
    }

    private Partner ensureDemoPartner(String username, String password, String name, String code, String bankAcct, String bank) {
        SysUser u = ensureUser(username, password, name, "partner");
        Partner p = partnerMapper.selectOne(new LambdaQueryWrapper<Partner>().eq(Partner::getUserId, u.getId()));
        if (p == null) {
            p = new Partner();
            p.setUserId(u.getId());
            p.setCode(code);
            p.setDisplayName(name);
            p.setType("INDIVIDUAL");
            p.setStatus("ACTIVE");
            p.setRiskFrozen(false);
            p.setApprovedAt(LocalDateTime.now(ZoneOffset.UTC));
            partnerMapper.insert(p);

            PartnerBalance bal = new PartnerBalance();
            bal.setPartnerId(p.getId());
            bal.setPending(MoneyUtils.ZERO);
            bal.setAvailable(MoneyUtils.ZERO);
            bal.setFrozen(MoneyUtils.ZERO);
            bal.setPaid(MoneyUtils.ZERO);
            bal.setRecovery(MoneyUtils.ZERO);
            bal.setDeduction(MoneyUtils.ZERO);
            balanceMapper.insert(bal);

            PartnerPayee payee = new PartnerPayee();
            payee.setPartnerId(p.getId());
            payee.setHolder(name);
            payee.setEncryptedAccount(cryptoService.encrypt(bankAcct));
            payee.setAccountMasked(cryptoService.maskBankAccount(bankAcct));
            payee.setBank(bank);
            payee.setStatus("VERIFIED");
            payee.setVerifiedAt(LocalDateTime.now(ZoneOffset.UTC));
            payeeMapper.insert(payee);
        }
        return p;
    }

    private void ensureProduct(String sku, Long catId, String name, String spec, String unit,
                               BigDecimal extPrice, BigDecimal intCost, String tags) {
        Product p = productMapper.selectOne(new LambdaQueryWrapper<Product>().eq(Product::getSku, sku));
        if (p == null) {
            p = new Product();
            p.setSku(sku);
            p.setCategoryId(catId);
            p.setName(name);
            p.setSpec(spec);
            p.setUnit(unit);
            p.setExternalPrice(extPrice);
            p.setInternalCost(intCost);
            p.setDescription("EJET 渠道合作标准产品，支持全生命周期项目交付与售后支持。");
            p.setDemoUrl("https://demo.ejet.example.com/" + sku.toLowerCase());
            p.setTags(tags);
            p.setStatus("PUBLISHED");
            productMapper.insert(p);

            ProductAsset a = new ProductAsset();
            a.setProductId(p.getId());
            a.setTitle(name + " — 产品彩页与方案介绍");
            a.setAssetUrl("https://docs.ejet.example.com/brochures/" + sku.toLowerCase() + ".pdf");
            a.setVisibility("PARTNER");
            a.setAssetType("PDF");
            a.setStatus("ACTIVE");
            assetMapper.insert(a);
        }
    }

    private void ensureRule(String ruleId, String scope, Long partnerId, Long categoryId, Long productId, BigDecimal rate) {
        CommissionRuleVersion existing = ruleMapper.selectOne(
                new LambdaQueryWrapper<CommissionRuleVersion>().eq(CommissionRuleVersion::getRuleId, ruleId).last("LIMIT 1"));
        if (existing == null) {
            CommissionRuleVersion r = new CommissionRuleVersion();
            r.setRuleId(ruleId);
            r.setVersion(1);
            r.setScope(scope);
            r.setPartnerId(partnerId);
            r.setCategoryId(categoryId);
            r.setProductId(productId);
            r.setBasisType("TAX_INCLUDED");
            r.setRate(rate);
            r.setValidFrom(LocalDateTime.now(ZoneOffset.UTC).minusDays(30));
            r.setStatus("PUBLISHED");
            ruleMapper.insert(r);
        }
    }

    private void ensureDemoCustomer(String code, String name, String industry, String region, Long partnerId) {
        Customer c = customerMapper.selectOne(new LambdaQueryWrapper<Customer>().eq(Customer::getCustomerCode, code));
        if (c == null) {
            String norm = cryptoService.normalizeCompanyName(name);
            c = new Customer();
            c.setCustomerCode(code);
            c.setLegalName(name);
            c.setNormalizedName(norm);
            c.setNameHmac(cryptoService.hmacHex(norm));
            c.setIndustry(industry);
            c.setRegion(region);
            c.setStatus("ACTIVE");
            customerMapper.insert(c);

            CustomerAssignmentHistory h = new CustomerAssignmentHistory();
            h.setCustomerId(c.getId());
            h.setPartnerId(partnerId);
            h.setEffectiveFrom(LocalDateTime.now(ZoneOffset.UTC));
            h.setReason("[DEMO] 初始归属演示数据");
            histMapper.insert(h);

            CustomerAssignmentCurrent cur = new CustomerAssignmentCurrent();
            cur.setCustomerId(c.getId());
            cur.setPartnerId(partnerId);
            cur.setAssignmentId(h.getId());
            curMapper.insert(cur);
        }
    }
}
