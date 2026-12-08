package com.ejet.partner.partner.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.common.R;
import com.ejet.partner.customer.entity.Customer;
import com.ejet.partner.customer.entity.CustomerAssignmentCurrent;
import com.ejet.partner.customer.entity.CustomerClaim;
import com.ejet.partner.customer.service.CustomerProtectionService;
import com.ejet.partner.customer.service.CustomerService;
import com.ejet.partner.ledger.entity.CommissionJournal;
import com.ejet.partner.ledger.entity.PartnerBalance;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.partner.entity.PartnerPayee;
import com.ejet.partner.partner.service.IncentiveService;
import com.ejet.partner.partner.service.PartnerService;
import com.ejet.partner.product.entity.ProductCategory;
import com.ejet.partner.product.service.ProductService;
import com.ejet.partner.sales.service.SalesOrderService;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.settlement.service.SettlementService;
import com.ejet.partner.system.entity.Notification;
import com.ejet.partner.system.mapper.NotificationMapper;
import com.ejet.partner.withdrawal.entity.Withdrawal;
import com.ejet.partner.withdrawal.service.WithdrawalService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/partner")
@SaCheckPermission("partner:portal")
@RequiredArgsConstructor
public class PartnerPortalController {
    private final CustomerService customerService;
    private final CustomerProtectionService protectionService;
    private final SalesOrderService orderService;
    private final ProductService productService;
    private final LedgerService ledgerService;
    private final SettlementService settlementService;
    private final WithdrawalService withdrawalService;
    private final PartnerService partnerService;
    private final IncentiveService incentiveService;
    private final NotificationMapper notificationMapper;

    public record ClaimReq(String submittedName, String identityCode, String industry, String region,
                           String contactName, String contactTitle, String contactPhone,
                           String projectName, String productCategory, BigDecimal budgetAmount,
                           String expectedSignDate, String demandNote) {}
    public record RenewReq(Integer extendDays, String reason) {}
    public record PayeeReq(String holder, String account, String bank) {}
    public record WithdrawalReq(BigDecimal amount, Long payeeId, String idempotencyKey) {}

    @GetMapping("/dashboard")
    public R<Map<String, Object>> dashboard() {
        Long partnerId = SecurityUtils.requirePartnerId();
        PartnerBalance bal = ledgerService.getBalance(partnerId);
        List<Customer> customers = customerService.listCustomersForPartner(partnerId, null);
        List<Map<String, Object>> orders = orderService.listOrdersForPartner(partnerId);

        BigDecimal totalSales = orders.stream()
                .map(o -> (BigDecimal) o.get("grossAmount"))
                .reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal totalExpected = orders.stream()
                .map(o -> (BigDecimal) o.get("expectedCommission"))
                .reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal totalReceived = orders.stream()
                .map(o -> (BigDecimal) o.get("receivedAmount"))
                .reduce(MoneyUtils.ZERO, BigDecimal::add);

        BigDecimal earnedSoFar = MoneyUtils.scale2(bal.getPending().add(bal.getAvailable())
                .add(bal.getFrozen()).add(bal.getPaid()).add(bal.getDeduction()));
        BigDecimal awaitingReceipt = MoneyUtils.scale2(totalExpected.subtract(earnedSoFar).max(BigDecimal.ZERO));

        com.ejet.partner.partner.entity.Partner me = partnerService.getById(partnerId);
        String referrerName = "无（直属公司）";
        if (me != null && me.getReferrerPartnerId() != null) {
            com.ejet.partner.partner.entity.Partner ref = partnerService.getById(me.getReferrerPartnerId());
            if (ref != null) {
                referrerName = ref.getDisplayName() + " (" + ref.getCode() + ")";
            }
        }
        Map<String, Object> profile = new LinkedHashMap<>();
        if (me != null) {
            profile.put("id", me.getId());
            profile.put("code", me.getCode());
            profile.put("displayName", me.getDisplayName());
            profile.put("type", me.getType());
            profile.put("status", me.getStatus());
            profile.put("riskFrozen", Boolean.TRUE.equals(me.getRiskFrozen()));
            profile.put("rankCode", me.getRankCode());
            profile.put("referrerPartnerId", me.getReferrerPartnerId());
            profile.put("referrerName", referrerName);
        }
        List<Map<String, Object>> mentees = partnerService.listDirectMentees(partnerId).stream().map(m -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", m.getId());
            item.put("code", m.getCode());
            item.put("displayName", m.getDisplayName());
            item.put("type", m.getType());
            item.put("rankCode", m.getRankCode());
            item.put("status", m.getStatus());
            return item;
        }).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("profile", profile);
        data.put("mentees", mentees);
        data.put("balance", bal);
        data.put("awaitingReceiptCommission", awaitingReceipt);
        data.put("totalSalesAmount", totalSales);
        data.put("totalReceivedAmount", totalReceived);
        data.put("totalExpectedCommission", totalExpected);
        data.put("customerCount", customers.size());
        data.put("orderCount", orders.size());
        data.put("window", settlementService.getWindowStatus(Instant.now()));
        return R.ok(data);
    }

    @PostMapping("/claims")
    public R<Map<String, Object>> submitClaim(@RequestBody ClaimReq req) {
        Long partnerId = SecurityUtils.requirePartnerId();
        return R.ok(customerService.submitClaim(partnerId, req.submittedName(), req.identityCode(),
                req.industry(), req.region(), req.contactName(), req.contactTitle(), req.contactPhone(),
                req.projectName(), req.productCategory(), req.budgetAmount(), req.expectedSignDate(),
                req.demandNote()));
    }

    @GetMapping("/claims")
    public R<List<CustomerClaim>> myClaims() {
        return R.ok(customerService.listClaimsForPartner(SecurityUtils.requirePartnerId()));
    }

    @GetMapping("/customers")
    public R<List<Customer>> myCustomers(@RequestParam(required = false) String keyword) {
        return R.ok(customerService.listCustomersForPartner(SecurityUtils.requirePartnerId(), keyword));
    }

    @GetMapping("/customers/{id}")
    public R<Map<String, Object>> myCustomerDetail(@PathVariable Long id) {
        Long partnerId = SecurityUtils.requirePartnerId();
        Customer c = customerService.getCustomerForPartner(partnerId, id);
        List<Map<String, Object>> orders = orderService.listOrdersForPartner(partnerId).stream()
                .filter(o -> id.equals(o.get("customerId")))
                .toList();
        return R.ok(Map.of("customer", c, "orders", orders));
    }

    @GetMapping("/orders")
    public R<List<Map<String, Object>>> myOrders() {
        return R.ok(orderService.listOrdersForPartner(SecurityUtils.requirePartnerId()));
    }

    @GetMapping("/orders/{id}")
    public R<Map<String, Object>> myOrderDetail(@PathVariable Long id) {
        return R.ok(orderService.getOrderDetailForPartner(SecurityUtils.requirePartnerId(), id));
    }

    @GetMapping("/products/categories")
    public R<List<ProductCategory>> productCategories() {
        return R.ok(productService.listCategories());
    }

    @GetMapping("/products")
    public R<List<Map<String, Object>>> products(@RequestParam(required = false) Long categoryId,
                                                 @RequestParam(required = false) String keyword) {
        return R.ok(productService.listForPartner(SecurityUtils.requirePartnerId(), categoryId, keyword));
    }

    @GetMapping("/products/{id}")
    public R<Map<String, Object>> productDetail(@PathVariable Long id) {
        return R.ok(productService.getForPartner(SecurityUtils.requirePartnerId(), id));
    }

    @GetMapping("/commissions/summary")
    public R<PartnerBalance> commissionSummary() {
        return R.ok(ledgerService.getBalance(SecurityUtils.requirePartnerId()));
    }

    @GetMapping("/commissions")
    public R<List<CommissionJournal>> myCommissions(@RequestParam(required = false) String month) {
        return R.ok(ledgerService.listJournalsForPartner(SecurityUtils.requirePartnerId(), month));
    }

    @GetMapping("/commissions/export")
    public ResponseEntity<byte[]> exportMyCommissions(@RequestParam(required = false) String month) {
        Long partnerId = SecurityUtils.requirePartnerId();
        List<CommissionJournal> list = ledgerService.listJournalsForPartner(partnerId, month);
        StringBuilder csv = new StringBuilder("\uFEFF流水号,事件类型,来源类型,来源ID,发生时间(UTC),说明\n");
        for (CommissionJournal j : list) {
            csv.append(j.getJournalNo()).append(',')
               .append(j.getEventType()).append(',')
               .append(j.getSourceType()).append(',')
               .append(j.getSourceId()).append(',')
               .append(j.getOccurredAt()).append(',')
               .append(j.getReason() == null ? "" : j.getReason().replace(",", " ")).append('\n');
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=ejet-partner-statement.csv")
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/settlements")
    public R<List<Map<String, Object>>> mySettlements() {
        return R.ok(settlementService.listPartnerSettlements(SecurityUtils.requirePartnerId()));
    }

    @GetMapping("/withdrawal-policy")
    public R<Map<String, Object>> withdrawalPolicy() {
        return R.ok(settlementService.getWindowStatus(Instant.now()));
    }

    @GetMapping("/payees")
    public R<List<PartnerPayee>> myPayees() {
        return R.ok(partnerService.listPayeesForPartner(SecurityUtils.requirePartnerId()));
    }

    @PostMapping("/payees")
    public R<PartnerPayee> addPayee(@RequestBody PayeeReq req) {
        return R.ok(partnerService.addPayee(SecurityUtils.requirePartnerId(), req.holder(), req.account(), req.bank(), false));
    }

    @PostMapping("/withdrawals")
    public R<Withdrawal> requestWithdrawal(@RequestBody WithdrawalReq req) {
        return R.ok(withdrawalService.requestWithdrawal(
                SecurityUtils.requirePartnerId(), req.amount(), req.payeeId(), req.idempotencyKey(), Instant.now()));
    }

    @GetMapping("/withdrawals")
    public R<List<Withdrawal>> myWithdrawals() {
        return R.ok(withdrawalService.listForPartner(SecurityUtils.requirePartnerId()));
    }

    @GetMapping("/withdrawals/{id}")
    public R<Withdrawal> myWithdrawalDetail(@PathVariable Long id) {
        return R.ok(withdrawalService.getForPartner(SecurityUtils.requirePartnerId(), id));
    }

    @PostMapping("/customers/{id}/renew")
    public R<CustomerAssignmentCurrent> renewCustomerProtection(@PathVariable Long id,
                                                                @RequestBody(required = false) RenewReq req) {
        return R.ok(protectionService.renewProtection(
                id, SecurityUtils.requirePartnerId(),
                req != null ? req.extendDays() : 30,
                req != null ? req.reason() : "渠道提交跟进续期"));
    }

    @GetMapping("/orders/{id}/timeline")
    public R<Map<String, Object>> orderCommissionTimeline(@PathVariable Long id) {
        Long partnerId = SecurityUtils.requirePartnerId();
        Map<String, Object> detail = orderService.getOrderDetailForPartner(partnerId, id);
        List<Map<String, Object>> journals = ledgerService.listJournalsWithEntries(partnerId, null);
        return R.ok(Map.of("order", detail, "journals", journals));
    }

    @GetMapping("/incentives")
    public R<Map<String, Object>> myIncentives() {
        return R.ok(incentiveService.getPartnerIncentiveProfile(SecurityUtils.requirePartnerId()));
    }

    @GetMapping("/notifications")
    public R<List<Notification>> myNotifications() {
        Long userId = SecurityUtils.currentUserId();
        return R.ok(notificationMapper.selectList(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getReceiverUserId, userId)
                .orderByDesc(Notification::getSentAt)
                .last("LIMIT 50")));
    }

    @PostMapping("/notifications/{id}/read")
    public R<Void> markNotificationRead(@PathVariable Long id) {
        Long userId = SecurityUtils.currentUserId();
        Notification n = notificationMapper.selectOne(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getId, id)
                .eq(Notification::getReceiverUserId, userId));
        if (n != null) {
            n.setState("READ");
            notificationMapper.updateById(n);
        }
        return R.ok();
    }

    @PostMapping("/withdrawals/{id}/cancel")
    public R<Withdrawal> cancelWithdrawal(@PathVariable Long id) {
        return R.ok(withdrawalService.cancelWithdrawal(SecurityUtils.requirePartnerId(), id));
    }
}
