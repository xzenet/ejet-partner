package com.ejet.partner.customer.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.CryptoService;
import com.ejet.partner.customer.entity.*;
import com.ejet.partner.customer.mapper.*;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.entity.PartnerRankConfig;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.partner.mapper.PartnerRankConfigMapper;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CustomerService {
    private final CustomerMapper customerMapper;
    private final CustomerContactMapper contactMapper;
    private final CustomerClaimMapper claimMapper;
    private final CustomerAssignmentCurrentMapper currentAssignMapper;
    private final CustomerAssignmentHistoryMapper historyAssignMapper;
    private final PartnerMapper partnerMapper;
    private final PartnerRankConfigMapper rankConfigMapper;
    private final CryptoService cryptoService;
    private final AuditService auditService;

    /**
     * Partner submits a customer claim.
     * Enforces rank-based maxActiveClaims quota; dedup uses HMAC-SHA256 without leaking other owners (CUS-02).
     */
    @Transactional
    public Map<String, Object> submitClaim(Long partnerId, String submittedName, String identityCode,
                                           String industry, String region, String contactName,
                                           String contactPhone, String demandNote) {
        return submitClaim(partnerId, submittedName, identityCode, industry, region,
                contactName, null, contactPhone, null, null, null, null, demandNote);
    }

    @Transactional
    public Map<String, Object> submitClaim(Long partnerId, String submittedName, String identityCode,
                                           String industry, String region, String contactName,
                                           String contactTitle, String contactPhone,
                                           String projectName, String productCategory,
                                           java.math.BigDecimal budgetAmount, String expectedSignDate,
                                           String demandNote) {
        if (submittedName == null || submittedName.isBlank()) {
            throw BizException.badRequest("客户单位名称不能为空");
        }
        // Enforce partner rank quota (maxActiveClaims)
        Partner partner = partnerMapper.selectById(partnerId);
        if (partner != null) {
            PartnerRankConfig rank = rankConfigMapper.selectById(
                    partner.getRankCode() == null ? "NORMAL" : partner.getRankCode());
            if (rank != null && rank.getMaxActiveClaims() != null) {
                Long activeCount = currentAssignMapper.selectCount(
                        new LambdaQueryWrapper<CustomerAssignmentCurrent>().eq(CustomerAssignmentCurrent::getPartnerId, partnerId));
                if (activeCount != null && activeCount >= rank.getMaxActiveClaims()) {
                    throw BizException.conflict("已达到当前职级（" + rank.getRankName() + "）有效客户报备上限：" + rank.getMaxActiveClaims() + " 家");
                }
            }
        }
        String normalized = cryptoService.normalizeCompanyName(submittedName);
        String nameHmac = cryptoService.hmacHex(normalized);
        String idHmac = (identityCode != null && !identityCode.isBlank())
                ? cryptoService.hmacHex(identityCode.trim().toUpperCase()) : null;
        String phoneHmac = (contactPhone != null && !contactPhone.isBlank())
                ? cryptoService.hmacHex(contactPhone.trim()) : null;

        Customer matched = findExistingCustomer(nameHmac, idHmac, phoneHmac);

        CustomerClaim claim = new CustomerClaim();
        claim.setApplicantPartnerId(partnerId);
        claim.setSubmittedName(submittedName.trim());
        claim.setNormalizedName(normalized);
        claim.setIdentityCode(identityCode == null || identityCode.isBlank() ? null : identityCode.trim().toUpperCase());
        claim.setIndustry(industry);
        claim.setRegion(region);
        claim.setContactName(contactName);
        claim.setContactTitle(contactTitle);
        if (contactPhone != null && !contactPhone.isBlank()) {
            claim.setContactPhoneEncrypted(cryptoService.encrypt(contactPhone.trim()));
            claim.setContactPhoneHmac(phoneHmac);
        }
        claim.setProjectName(projectName);
        claim.setProductCategory(productCategory);
        claim.setBudgetAmount(budgetAmount);
        claim.setExpectedSignDate(expectedSignDate);
        claim.setDemandNote(demandNote);
        claim.setMatchKeyHash(nameHmac);
        if (matched != null) {
            claim.setMatchedCustomerId(matched.getId());
            claim.setStatus("CONFLICT");
        } else {
            claim.setStatus("SUBMITTED");
        }
        claim.setCreatedBy(SecurityUtils.currentUserId());
        claimMapper.insert(claim);

        auditService.record("CLAIM_SUBMIT", "customer_claim", claim.getId(), null,
                Map.of("partnerId", partnerId, "status", claim.getStatus()), "提交客户报备");

        // Uniform response: never leak owner name, contact, or transaction status
        String notice = "CONFLICT".equals(claim.getStatus())
                ? "报备已提交，系统检测到潜在重复线索，已转交管理员核查"
                : "报备已提交，等待管理员审核";

        return Map.of(
                "claimId", claim.getId(),
                "status", claim.getStatus(),
                "notice", notice
        );
    }

    private Customer findExistingCustomer(String nameHmac, String idHmac, String phoneHmac) {
        if (idHmac != null) {
            Customer byId = customerMapper.selectOne(new LambdaQueryWrapper<Customer>().eq(Customer::getIdentityHmac, idHmac));
            if (byId != null) return byId;
        }
        Customer byName = customerMapper.selectOne(new LambdaQueryWrapper<Customer>().eq(Customer::getNameHmac, nameHmac));
        if (byName != null) return byName;
        if (phoneHmac != null) {
            CustomerContact contact = contactMapper.selectOne(new LambdaQueryWrapper<CustomerContact>()
                    .eq(CustomerContact::getPhoneHmac, phoneHmac).last("LIMIT 1"));
            if (contact != null) {
                return customerMapper.selectById(contact.getCustomerId());
            }
        }
        return null;
    }

    /**
     * Approves a customer claim inside a single transaction with row-level locks
     * so two concurrent claims for the same customer can NEVER both be approved (CUS-01).
     */
    @Transactional
    public Customer approveClaim(Long claimId, String reason) {
        CustomerClaim claim = claimMapper.selectByIdForUpdate(claimId);
        if (claim == null) {
            throw BizException.notFound("报备单不存在");
        }
        if (!"SUBMITTED".equals(claim.getStatus()) && !"CONFLICT".equals(claim.getStatus())) {
            throw BizException.conflict("报备单当前状态不可审核: " + claim.getStatus());
        }

        // Re-check matching customer under transaction
        String idHmac = claim.getIdentityCode() != null ? cryptoService.hmacHex(claim.getIdentityCode()) : null;
        Customer existing = findExistingCustomer(claim.getMatchKeyHash(), idHmac, claim.getContactPhoneHmac());
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Long actorId = SecurityUtils.currentUserId();

        Customer customer;
        if (existing != null) {
            // Lock customer and current assignment to prevent concurrent dual-approval
            customer = customerMapper.selectByIdForUpdate(existing.getId());
            CustomerAssignmentCurrent cur = currentAssignMapper.selectByCustomerIdForUpdate(customer.getId());
            if (cur != null && cur.getPartnerId() != null) {
                claim.setStatus("CONFLICT");
                claim.setMatchedCustomerId(customer.getId());
                claim.setReason("该客户已存在生效归属，无法重复批准");
                claim.setReviewBy(actorId);
                claim.setReviewAt(now);
                claimMapper.updateById(claim);
                throw BizException.conflict("该客户已存在生效归属，已标记为冲突审查");
            }
        } else {
            customer = new Customer();
            customer.setCustomerCode("CUST-" + System.currentTimeMillis() + "-" + (100 + new Random().nextInt(900)));
            customer.setLegalName(claim.getSubmittedName());
            customer.setNormalizedName(claim.getNormalizedName());
            customer.setIdentityCode(claim.getIdentityCode());
            customer.setNameHmac(claim.getMatchKeyHash());
            customer.setIdentityHmac(idHmac);
            customer.setIndustry(claim.getIndustry());
            customer.setRegion(claim.getRegion());
            customer.setStatus("ACTIVE");
            customer.setCreatedBy(actorId);
            customerMapper.insert(customer);

            if (claim.getContactName() != null && claim.getContactPhoneEncrypted() != null) {
                CustomerContact contact = new CustomerContact();
                contact.setCustomerId(customer.getId());
                contact.setName(claim.getContactName());
                contact.setEncryptedPhone(claim.getContactPhoneEncrypted());
                contact.setPhoneMasked(cryptoService.maskPhone(cryptoService.decrypt(claim.getContactPhoneEncrypted())));
                contact.setPhoneHmac(claim.getContactPhoneHmac());
                contact.setContactScope("PARTNER_VISIBLE");
                contact.setCreatedBy(actorId);
                contactMapper.insert(contact);
            }
        }

        // Create assignment history + current assignment
        CustomerAssignmentHistory history = new CustomerAssignmentHistory();
        history.setCustomerId(customer.getId());
        history.setPartnerId(claim.getApplicantPartnerId());
        history.setEffectiveFrom(now);
        history.setSourceClaimId(claim.getId());
        history.setApprovedBy(actorId);
        history.setReason(reason == null ? "报备审核通过" : reason);
        history.setCreatedBy(actorId);
        historyAssignMapper.insert(history);

        CustomerAssignmentCurrent cur = currentAssignMapper.selectByCustomerIdForUpdate(customer.getId());
        if (cur == null) {
            cur = new CustomerAssignmentCurrent();
            cur.setCustomerId(customer.getId());
            cur.setPartnerId(claim.getApplicantPartnerId());
            cur.setAssignmentId(history.getId());
            cur.setProtectionStage("LEAD_PROTECTED");
            cur.setProtectionUntil(now.plusDays(CustomerProtectionService.DEFAULT_LEAD_DAYS));
            cur.setRenewCount(0);
            cur.setCreatedBy(actorId);
            currentAssignMapper.insert(cur);
        } else {
            cur.setPartnerId(claim.getApplicantPartnerId());
            cur.setAssignmentId(history.getId());
            cur.setProtectionStage("LEAD_PROTECTED");
            cur.setProtectionUntil(now.plusDays(CustomerProtectionService.DEFAULT_LEAD_DAYS));
            cur.setRenewCount(0);
            cur.setReleasedAt(null);
            cur.setReleasedReason(null);
            currentAssignMapper.updateById(cur);
        }

        claim.setMatchedCustomerId(customer.getId());
        claim.setStatus("APPROVED");
        claim.setReason(reason);
        claim.setReviewBy(actorId);
        claim.setReviewAt(now);
        claimMapper.updateById(claim);

        auditService.record("CLAIM_APPROVE", "customer", customer.getId(), null,
                Map.of("claimId", claimId, "partnerId", claim.getApplicantPartnerId(), "assignmentId", history.getId()),
                reason);
        return customer;
    }

    @Transactional
    public CustomerClaim rejectClaim(Long claimId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw BizException.badRequest("驳回报备必须填写原因");
        }
        CustomerClaim claim = claimMapper.selectByIdForUpdate(claimId);
        if (claim == null) {
            throw BizException.notFound("报备单不存在");
        }
        if ("APPROVED".equals(claim.getStatus())) {
            throw BizException.conflict("已批准的报备不可驳回");
        }
        claim.setStatus("REJECTED");
        claim.setReason(reason);
        claim.setReviewBy(SecurityUtils.currentUserId());
        claim.setReviewAt(LocalDateTime.now(ZoneOffset.UTC));
        claimMapper.updateById(claim);

        auditService.record("CLAIM_REJECT", "customer_claim", claimId, null, Map.of("status", "REJECTED"), reason);
        return claim;
    }

    /**
     * Transfers customer ownership to a new partner (or null for house account).
     * Historical orders retain their original partner_id_snapshot; old partner loses access to customer profile (CUS-03).
     */
    @Transactional
    public CustomerAssignmentCurrent transferCustomer(Long customerId, Long newPartnerId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw BizException.badRequest("归属转移必须填写原因");
        }
        Customer customer = customerMapper.selectByIdForUpdate(customerId);
        if (customer == null) {
            throw BizException.notFound("客户不存在");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Long actorId = SecurityUtils.currentUserId();

        CustomerAssignmentCurrent cur = currentAssignMapper.selectByCustomerIdForUpdate(customerId);
        Long oldPartnerId = cur == null ? null : cur.getPartnerId();
        if (cur != null && cur.getAssignmentId() != null) {
            CustomerAssignmentHistory oldHist = historyAssignMapper.selectById(cur.getAssignmentId());
            if (oldHist != null && oldHist.getEffectiveTo() == null) {
                oldHist.setEffectiveTo(now);
                historyAssignMapper.updateById(oldHist);
            }
        }

        CustomerAssignmentHistory newHist = new CustomerAssignmentHistory();
        newHist.setCustomerId(customerId);
        newHist.setPartnerId(newPartnerId);
        newHist.setEffectiveFrom(now);
        newHist.setApprovedBy(actorId);
        newHist.setReason(reason);
        newHist.setCreatedBy(actorId);
        historyAssignMapper.insert(newHist);

        if (cur == null) {
            cur = new CustomerAssignmentCurrent();
            cur.setCustomerId(customerId);
            cur.setPartnerId(newPartnerId);
            cur.setAssignmentId(newHist.getId());
            cur.setCreatedBy(actorId);
            currentAssignMapper.insert(cur);
        } else {
            cur.setPartnerId(newPartnerId);
            cur.setAssignmentId(newHist.getId());
            currentAssignMapper.updateById(cur);
        }

        auditService.record("CUSTOMER_TRANSFER", "customer", customerId,
                Map.of("partnerId", String.valueOf(oldPartnerId)),
                Map.of("partnerId", String.valueOf(newPartnerId), "assignmentId", newHist.getId()),
                reason);
        return cur;
    }

    public List<Customer> listCustomersForPartner(Long partnerId, String keyword) {
        List<CustomerAssignmentCurrent> assigns = currentAssignMapper.selectList(
                new LambdaQueryWrapper<CustomerAssignmentCurrent>().eq(CustomerAssignmentCurrent::getPartnerId, partnerId));
        if (assigns.isEmpty()) return Collections.emptyList();
        List<Long> ids = assigns.stream().map(CustomerAssignmentCurrent::getCustomerId).toList();
        LambdaQueryWrapper<Customer> qw = new LambdaQueryWrapper<Customer>().in(Customer::getId, ids);
        if (keyword != null && !keyword.isBlank()) {
            qw.like(Customer::getLegalName, keyword.trim());
        }
        qw.orderByDesc(Customer::getId);
        return customerMapper.selectList(qw);
    }

    public Customer getCustomerForPartner(Long partnerId, Long customerId) {
        CustomerAssignmentCurrent cur = currentAssignMapper.selectById(customerId);
        if (cur == null || !partnerId.equals(cur.getPartnerId())) {
            // Uniform 404: do not reveal existence of other partners' or transferred customers
            throw BizException.notFound("资源不存在");
        }
        Customer c = customerMapper.selectById(customerId);
        if (c == null) throw BizException.notFound("资源不存在");
        return c;
    }

    public List<CustomerClaim> listClaimsForPartner(Long partnerId) {
        List<CustomerClaim> claims = claimMapper.selectList(new LambdaQueryWrapper<CustomerClaim>()
                .eq(CustomerClaim::getApplicantPartnerId, partnerId)
                .orderByDesc(CustomerClaim::getCreatedAt));
        // Redact internal match info for partners
        claims.forEach(c -> {
            c.setContactPhoneEncrypted(null);
            c.setContactPhoneHmac(null);
            c.setMatchedCustomerId(null);
        });
        return claims;
    }

    public List<CustomerClaim> listAllClaims(String status) {
        LambdaQueryWrapper<CustomerClaim> qw = new LambdaQueryWrapper<CustomerClaim>().orderByDesc(CustomerClaim::getCreatedAt);
        if (status != null && !status.isBlank()) {
            qw.eq(CustomerClaim::getStatus, status);
        }
        List<CustomerClaim> claims = claimMapper.selectList(qw);
        claims.forEach(c -> c.setContactPhoneEncrypted(null));
        return claims;
    }

    public List<Map<String, Object>> listAllCustomersWithOwner() {
        List<Customer> customers = customerMapper.selectList(new LambdaQueryWrapper<Customer>().orderByDesc(Customer::getId));
        List<CustomerAssignmentCurrent> assigns = currentAssignMapper.selectList(null);
        Map<Long, CustomerAssignmentCurrent> assignMap = new HashMap<>();
        for (CustomerAssignmentCurrent a : assigns) assignMap.put(a.getCustomerId(), a);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Customer c : customers) {
            CustomerAssignmentCurrent a = assignMap.get(c.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("customerCode", c.getCustomerCode());
            m.put("legalName", c.getLegalName());
            m.put("industry", c.getIndustry());
            m.put("region", c.getRegion());
            m.put("status", c.getStatus());
            m.put("partnerId", a != null ? a.getPartnerId() : null);
            m.put("assignmentId", a != null ? a.getAssignmentId() : null);
            m.put("createdAt", c.getCreatedAt());
            out.add(m);
        }
        return out;
    }
}
