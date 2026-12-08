package com.ejet.partner.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.common.R;
import com.ejet.partner.customer.entity.Customer;
import com.ejet.partner.customer.entity.CustomerAssignmentCurrent;
import com.ejet.partner.customer.entity.CustomerClaim;
import com.ejet.partner.customer.service.CustomerProtectionService;
import com.ejet.partner.customer.service.CustomerService;
import com.ejet.partner.finance.entity.Receipt;
import com.ejet.partner.finance.entity.Refund;
import com.ejet.partner.finance.service.ReceiptRefundService;
import com.ejet.partner.ledger.entity.JournalReconcileMark;
import com.ejet.partner.ledger.entity.PartnerBalance;
import com.ejet.partner.ledger.mapper.PartnerBalanceMapper;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.entity.PartnerPayee;
import com.ejet.partner.partner.entity.PartnerRankConfig;
import com.ejet.partner.partner.entity.TierBonusRule;
import com.ejet.partner.partner.service.IncentiveService;
import com.ejet.partner.partner.service.PartnerService;
import com.ejet.partner.product.entity.Product;
import com.ejet.partner.product.entity.ProductAsset;
import com.ejet.partner.product.entity.ProductCategory;
import com.ejet.partner.product.service.ProductService;
import com.ejet.partner.sales.entity.CommissionRuleVersion;
import com.ejet.partner.sales.entity.OrderAdjustment;
import com.ejet.partner.sales.entity.SalesOrder;
import com.ejet.partner.sales.service.CommissionRuleService;
import com.ejet.partner.sales.service.SalesOrderService;
import com.ejet.partner.settlement.entity.SettlementBatch;
import com.ejet.partner.settlement.entity.SettlementPolicy;
import com.ejet.partner.settlement.service.SettlementService;
import com.ejet.partner.system.entity.BusinessAudit;
import com.ejet.partner.system.entity.SystemConfig;
import com.ejet.partner.system.mapper.BusinessAuditMapper;
import com.ejet.partner.system.mapper.SystemConfigMapper;
import com.ejet.partner.withdrawal.entity.PaymentVoucher;
import com.ejet.partner.withdrawal.entity.Withdrawal;
import com.ejet.partner.withdrawal.service.WithdrawalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {
    private final PartnerService partnerService;
    private final IncentiveService incentiveService;
    private final CustomerService customerService;
    private final CustomerProtectionService protectionService;
    private final ProductService productService;
    private final CommissionRuleService ruleService;
    private final SalesOrderService orderService;
    private final ReceiptRefundService receiptRefundService;
    private final LedgerService ledgerService;
    private final PartnerBalanceMapper balanceMapper;
    private final SettlementService settlementService;
    private final WithdrawalService withdrawalService;
    private final BusinessAuditMapper auditMapper;
    private final SystemConfigMapper configMapper;

    public record CreatePartnerReq(String username, String password, String displayName, String code, String type,
                                   String rankCode, Boolean riskFrozen, String status, Long referrerPartnerId) {}
    public record StatusReq(String status, String reason) {}
    public record BindReferrerReq(Long referrerPartnerId, Integer validMonths) {}
    public record RunTierBonusReq(String yearMonth) {}
    public record VerifyPayeeReq(boolean approve, String reason) {}
    public record ReasonReq(String reason) {}
    public record TransferReq(Long newPartnerId, String reason) {}
    public record PromoteOppReq(Integer days, String reason) {}
    public record FinalSettleReq(BigDecimal finalActualCost, String reason) {}
    public record MarkReconcileReq(Integer reconciledFlag, String remark) {}
    public record CreateOrderReq(Long customerId, String projectName, String internalRemark,
                                 Boolean zeroCommissionApproved, List<SalesOrderService.OrderItemRequest> items) {}
    public record UpdateOrderAmountReq(BigDecimal grossAmount) {}
    public record AdjustOrderReq(Long orderItemId, String type, BigDecimal delta, String reason) {}
    public record CreateReceiptReq(Long orderId, BigDecimal amount, String paymentMethod,
                                   LocalDateTime receivedAt, String externalRef, Long proofFileId) {}
    public record ConfirmAllocReq(Map<Long, BigDecimal> allocations) {}
    public record CreateRefundReq(Long originalReceiptId, BigDecimal amount, String reason, Long proofFileId) {}
    public record PreviewSettlementReq(LocalDateTime periodStart, LocalDateTime periodEnd, LocalDateTime asOfUtc) {}
    public record RecordPaymentReq(String transactionNo, BigDecimal actualAmount, BigDecimal deductionAmount, Long proofFileId) {}

    @GetMapping("/dashboard")
    @SaCheckPermission("dashboard:admin")
    public R<Map<String, Object>> dashboard() {
        List<Partner> partners = partnerService.listAll();
        List<Map<String, Object>> customers = customerService.listAllCustomersWithOwner();
        List<SalesOrder> orders = orderService.listAllOrders();
        List<PartnerBalance> balances = balanceMapper.selectList(null);
        List<CustomerClaim> pendingClaims = customerService.listAllClaims("SUBMITTED");
        List<Withdrawal> pendingWithdrawals = withdrawalService.listAllForAdmin("REQUESTED");

        BigDecimal totalSales = orders.stream().filter(o -> !"DRAFT".equals(o.getStatus()))
                .map(SalesOrder::getGrossAmount).reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal totalReceived = orders.stream().filter(o -> !"DRAFT".equals(o.getStatus()))
                .map(SalesOrder::getReceivedAmount).reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal totalExpected = orders.stream().filter(o -> !"DRAFT".equals(o.getStatus()))
                .map(SalesOrder::getExpectedCommission).reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal pendingComm = balances.stream().map(PartnerBalance::getPending).reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal availableComm = balances.stream().map(PartnerBalance::getAvailable).reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal frozenComm = balances.stream().map(PartnerBalance::getFrozen).reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal paidComm = balances.stream().map(PartnerBalance::getPaid).reduce(MoneyUtils.ZERO, BigDecimal::add);
        BigDecimal recoveryComm = balances.stream().map(PartnerBalance::getRecovery).reduce(MoneyUtils.ZERO, BigDecimal::add);

        // Partner sales ranking
        Map<Long, BigDecimal> salesByPartner = new HashMap<>();
        for (SalesOrder o : orders) {
            if (!"DRAFT".equals(o.getStatus()) && o.getPartnerIdSnapshot() != null) {
                salesByPartner.merge(o.getPartnerIdSnapshot(), o.getGrossAmount(), BigDecimal::add);
            }
        }
        List<Map<String, Object>> ranking = partners.stream()
                .map(p -> Map.<String, Object>of(
                        "partnerId", p.getId(),
                        "displayName", p.getDisplayName(),
                        "code", p.getCode(),
                        "salesAmount", MoneyUtils.scale2(salesByPartner.getOrDefault(p.getId(), MoneyUtils.ZERO))))
                .sorted((a, b) -> ((BigDecimal) b.get("salesAmount")).compareTo((BigDecimal) a.get("salesAmount")))
                .toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("totalSales", totalSales);
        res.put("totalReceived", totalReceived);
        res.put("totalReceivable", MoneyUtils.scale2(totalSales.subtract(totalReceived)));
        res.put("expectedCommission", totalExpected);
        res.put("pendingCommission", pendingComm);
        res.put("availableCommission", availableComm);
        res.put("frozenCommission", frozenComm);
        res.put("paidCommission", paidComm);
        res.put("recoveryCommission", recoveryComm);
        res.put("partnerCount", partners.size());
        res.put("customerCount", customers.size());
        res.put("orderCount", orders.size());
        res.put("pendingClaimCount", pendingClaims.size());
        res.put("pendingWithdrawalCount", pendingWithdrawals.size());
        res.put("partnerRanking", ranking);
        return R.ok(res);
    }

    // --- Partners ---
    public record UpdatePartnerReq(String code, String displayName, String type, String rankCode,
                                   Boolean riskFrozen, String status, String newPassword, Long referrerPartnerId) {}

    @GetMapping("/partners")
    @SaCheckPermission("partner:manage")
    public R<List<Partner>> listPartners() {
        return R.ok(partnerService.listAll());
    }

    @PostMapping("/partners")
    @SaCheckPermission("partner:manage")
    public R<Partner> createPartner(@RequestBody CreatePartnerReq req) {
        return R.ok(partnerService.createPartner(
                req.username(), req.password(), req.displayName(), req.code(), req.type(),
                req.rankCode(), req.riskFrozen(), req.status(), req.referrerPartnerId()));
    }

    @PutMapping("/partners/{id}")
    @SaCheckPermission("partner:manage")
    public R<Partner> updatePartner(@PathVariable Long id, @RequestBody UpdatePartnerReq req) {
        return R.ok(partnerService.updatePartner(
                id, req.code(), req.displayName(), req.type(), req.rankCode(),
                req.riskFrozen(), req.status(), req.newPassword(), req.referrerPartnerId()));
    }

    @GetMapping("/partners/{id}/detail")
    @SaCheckPermission("partner:manage")
    public R<Map<String, Object>> partnerDetail(@PathVariable Long id) {
        Partner partner = partnerService.getById(id);
        Partner referrer = partner.getReferrerPartnerId() != null ? partnerService.getById(partner.getReferrerPartnerId()) : null;
        PartnerBalance balance = balanceMapper.selectOne(
                new LambdaQueryWrapper<PartnerBalance>().eq(PartnerBalance::getPartnerId, id));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("partner", partner);
        res.put("username", partnerService.getUsername(partner.getUserId()));
        res.put("referrer", referrer);
        res.put("mentees", partnerService.listDirectMentees(id));
        res.put("balance", balance);
        res.put("incentive", incentiveService.getPartnerIncentiveProfile(id));
        res.put("customers", customerService.listCustomersForPartner(id, null));
        res.put("claims", customerService.listClaimsForPartner(id));
        res.put("orders", orderService.listOrdersForPartner(id));
        res.put("withdrawals", withdrawalService.listForPartner(id));
        res.put("journals", ledgerService.listJournalsForPartner(id, null));
        res.put("payees", partnerService.listPayeesForPartner(id));
        return R.ok(res);
    }

    @PostMapping("/partners/{id}/status")
    @SaCheckPermission("partner:manage")
    public R<Partner> updatePartnerStatus(@PathVariable Long id, @RequestBody StatusReq req) {
        return R.ok(partnerService.updatePartnerStatus(id, req.status(), req.reason()));
    }

    @GetMapping("/partners/{id}/payees")
    @SaCheckPermission("partner:manage")
    public R<List<PartnerPayee>> listPartnerPayees(@PathVariable Long id) {
        return R.ok(partnerService.listPayeesForPartner(id));
    }

    @PostMapping("/payees/{id}/verify")
    @SaCheckPermission("partner:manage")
    public R<PartnerPayee> verifyPayee(@PathVariable Long id, @RequestBody VerifyPayeeReq req) {
        return R.ok(partnerService.verifyPayee(id, req.approve(), req.reason()));
    }

    // --- Claims & Customers ---
    @GetMapping("/claims")
    @SaCheckPermission("claim:review")
    public R<List<CustomerClaim>> listClaims(@RequestParam(required = false) String status) {
        return R.ok(customerService.listAllClaims(status));
    }

    @PostMapping("/claims/{id}/approve")
    @SaCheckPermission("claim:review")
    public R<Customer> approveClaim(@PathVariable Long id, @RequestBody(required = false) ReasonReq req) {
        return R.ok(customerService.approveClaim(id, req != null ? req.reason() : null));
    }

    @PostMapping("/claims/{id}/reject")
    @SaCheckPermission("claim:review")
    public R<CustomerClaim> rejectClaim(@PathVariable Long id, @RequestBody ReasonReq req) {
        return R.ok(customerService.rejectClaim(id, req.reason()));
    }

    @GetMapping("/customers")
    @SaCheckPermission("customer:view")
    public R<List<Map<String, Object>>> listCustomers() {
        return R.ok(customerService.listAllCustomersWithOwner());
    }

    @PostMapping("/customers/{id}/transfer")
    @SaCheckPermission("customer:transfer")
    public R<CustomerAssignmentCurrent> transferCustomer(@PathVariable Long id, @RequestBody TransferReq req) {
        return R.ok(customerService.transferCustomer(id, req.newPartnerId(), req.reason()));
    }

    // --- Products ---
    @GetMapping("/products/categories")
    @SaCheckPermission("product:view")
    public R<List<ProductCategory>> categories() {
        return R.ok(productService.listCategories());
    }

    @GetMapping("/products")
    @SaCheckPermission("product:view")
    public R<List<Map<String, Object>>> listProducts(@RequestParam(required = false) Long categoryId,
                                                     @RequestParam(required = false) String keyword) {
        return R.ok(productService.listForAdmin(categoryId, keyword));
    }

    @PostMapping("/products")
    @SaCheckPermission("product:manage")
    public R<Product> createProduct(@RequestBody Product req) {
        return R.ok(productService.createProduct(req));
    }

    @PutMapping("/products/{id}")
    @SaCheckPermission("product:manage")
    public R<Product> updateProduct(@PathVariable Long id, @RequestBody Product req) {
        return R.ok(productService.updateProduct(id, req));
    }

    @PostMapping("/products/assets")
    @SaCheckPermission("product:manage")
    public R<ProductAsset> addProductAsset(@RequestBody ProductAsset req) {
        return R.ok(productService.addAsset(req));
    }

    @PostMapping("/categories")
    @SaCheckPermission("product:manage")
    public R<ProductCategory> createCategory(@RequestBody ProductCategory req) {
        return R.ok(productService.createCategory(req.getName(), req.getSortOrder()));
    }

    @PutMapping("/categories/{id}")
    @SaCheckPermission("product:manage")
    public R<ProductCategory> updateCategory(@PathVariable Long id, @RequestBody ProductCategory req) {
        return R.ok(productService.updateCategory(id, req.getName(), req.getSortOrder(), req.getStatus()));
    }

    // --- Commission Rules ---
    @GetMapping("/rules")
    @SaCheckPermission("rule:manage")
    public R<List<CommissionRuleVersion>> listRules() {
        return R.ok(ruleService.listAll());
    }

    @PostMapping("/rules")
    @SaCheckPermission("rule:manage")
    public R<CommissionRuleVersion> createRule(@RequestBody CommissionRuleVersion req) {
        return R.ok(ruleService.createRule(req));
    }

    @PutMapping("/rules/{id}")
    @SaCheckPermission("rule:manage")
    public R<CommissionRuleVersion> updateRule(@PathVariable Long id, @RequestBody CommissionRuleVersion req) {
        return R.ok(ruleService.updateRule(id, req));
    }

    @PostMapping("/rules/{id}/publish")
    @SaCheckPermission("rule:manage")
    public R<CommissionRuleVersion> publishRule(@PathVariable Long id) {
        return R.ok(ruleService.publishRule(id));
    }

    @PostMapping("/rules/{id}/retire")
    @SaCheckPermission("rule:manage")
    public R<CommissionRuleVersion> retireRule(@PathVariable Long id) {
        return R.ok(ruleService.retireRule(id));
    }

    // --- Orders ---
    @GetMapping("/orders")
    @SaCheckPermission("customer:view")
    public R<List<SalesOrder>> listOrders() {
        return R.ok(orderService.listAllOrders());
    }

    @GetMapping("/orders/{id}")
    @SaCheckPermission("customer:view")
    public R<Map<String, Object>> getOrder(@PathVariable Long id) {
        return R.ok(orderService.getOrderDetailForAdmin(id));
    }

    @PostMapping("/orders")
    @SaCheckPermission("order:manage")
    public R<Map<String, Object>> createOrder(@RequestBody CreateOrderReq req) {
        return R.ok(orderService.createDraftOrder(req.customerId(), req.projectName(),
                req.internalRemark(), req.zeroCommissionApproved(), req.items()));
    }

    @PutMapping("/orders/{id}/amount")
    @SaCheckPermission("order:manage")
    public R<SalesOrder> updateOrderAmount(@PathVariable Long id, @RequestBody UpdateOrderAmountReq req) {
        return R.ok(orderService.updateOrderAmount(id, req.grossAmount()));
    }

    @PostMapping("/orders/{id}/confirm")
    @SaCheckPermission("order:confirm")
    public R<Map<String, Object>> confirmOrder(@PathVariable Long id) {
        return R.ok(orderService.confirmOrder(id));
    }

    @PostMapping("/orders/{id}/adjustments")
    @SaCheckPermission("order:adjust")
    public R<OrderAdjustment> adjustOrder(@PathVariable Long id, @RequestBody AdjustOrderReq req) {
        return R.ok(orderService.adjustConfirmedOrder(id, req.orderItemId(), req.type(), req.delta(), req.reason()));
    }

    // --- Receipts & Refunds ---
    @GetMapping("/receipts")
    @SaCheckPermission("receipt:create")
    public R<List<Receipt>> listReceipts() {
        return R.ok(receiptRefundService.listReceipts());
    }

    @PostMapping("/receipts")
    @SaCheckPermission("receipt:create")
    public R<Receipt> createReceipt(@RequestBody CreateReceiptReq req) {
        return R.ok(receiptRefundService.createReceipt(req.orderId(), req.amount(), req.paymentMethod(),
                req.receivedAt(), req.externalRef(), req.proofFileId()));
    }

    @PostMapping("/receipts/{id}/confirm")
    @SaCheckPermission("receipt:confirm")
    public R<Receipt> confirmReceipt(@PathVariable Long id, @RequestBody(required = false) ConfirmAllocReq req) {
        return R.ok(receiptRefundService.confirmReceipt(id, req != null ? req.allocations() : null));
    }

    @GetMapping("/refunds")
    @SaCheckPermission("refund:create")
    public R<List<Refund>> listRefunds() {
        return R.ok(receiptRefundService.listRefunds());
    }

    @PostMapping("/refunds")
    @SaCheckPermission("refund:create")
    public R<Refund> createRefund(@RequestBody CreateRefundReq req) {
        return R.ok(receiptRefundService.createRefund(req.originalReceiptId(), req.amount(), req.reason(), req.proofFileId()));
    }

    @PostMapping("/refunds/{id}/confirm")
    @SaCheckPermission("refund:confirm")
    public R<Refund> confirmRefund(@PathVariable Long id, @RequestBody(required = false) ConfirmAllocReq req) {
        return R.ok(receiptRefundService.confirmRefund(id, req != null ? req.allocations() : null));
    }

    // --- Settlements ---
    @GetMapping("/settlements/policy")
    @SaCheckPermission("dashboard:admin")
    public R<SettlementPolicy> getPolicy() {
        return R.ok(settlementService.getActivePolicy());
    }

    @PutMapping("/settlements/policy")
    @SaCheckPermission("settings:manage")
    public R<SettlementPolicy> updatePolicy(@RequestBody SettlementPolicy req) {
        return R.ok(settlementService.updatePolicy(req));
    }

    @GetMapping("/settlements")
    @SaCheckPermission("dashboard:admin")
    public R<List<SettlementBatch>> listSettlements() {
        return R.ok(settlementService.listBatches());
    }

    @PostMapping("/settlements/preview")
    @SaCheckPermission("settlement:approve")
    public R<SettlementBatch> previewSettlement(@RequestBody(required = false) PreviewSettlementReq req) {
        return R.ok(settlementService.previewBatch(
                req != null ? req.periodStart() : null,
                req != null ? req.periodEnd() : null,
                req != null ? req.asOfUtc() : null));
    }

    @PostMapping("/settlements/{id}/approve")
    @SaCheckPermission("settlement:approve")
    public R<SettlementBatch> approveSettlement(@PathVariable Long id) {
        return R.ok(settlementService.approveBatch(id));
    }

    // --- Withdrawals ---
    @GetMapping("/withdrawals")
    @SaCheckPermission("withdrawal:view")
    public R<List<Withdrawal>> listWithdrawals(@RequestParam(required = false) String state) {
        return R.ok(withdrawalService.listAllForAdmin(state));
    }

    @PostMapping("/withdrawals/{id}/approve")
    @SaCheckPermission("withdrawal:approve")
    public R<Withdrawal> approveWithdrawal(@PathVariable Long id, @RequestBody(required = false) ReasonReq req) {
        return R.ok(withdrawalService.approveWithdrawal(id, req != null ? req.reason() : "审核通过"));
    }

    @PostMapping("/withdrawals/{id}/reject")
    @SaCheckPermission("withdrawal:approve")
    public R<Withdrawal> rejectWithdrawal(@PathVariable Long id, @RequestBody ReasonReq req) {
        return R.ok(withdrawalService.rejectWithdrawal(id, req.reason()));
    }

    @PostMapping("/withdrawals/{id}/mark-review")
    @SaCheckPermission("withdrawal:pay")
    public R<Withdrawal> markPaymentReview(@PathVariable Long id, @RequestBody ReasonReq req) {
        return R.ok(withdrawalService.markPaymentReview(id, req.reason()));
    }

    @PostMapping("/withdrawals/{id}/record-payment")
    @SaCheckPermission("withdrawal:pay")
    public R<PaymentVoucher> recordPayment(@PathVariable Long id, @RequestBody RecordPaymentReq req) {
        return R.ok(withdrawalService.recordPayment(id, req.transactionNo(), req.actualAmount(),
                req.deductionAmount(), req.proofFileId()));
    }

    @PostMapping("/customers/{id}/promote-opp")
    @SaCheckPermission("claim:review")
    public R<CustomerAssignmentCurrent> promoteCustomerToOpp(@PathVariable Long id,
                                                             @RequestBody(required = false) PromoteOppReq req) {
        return R.ok(protectionService.promoteToOpportunity(
                id, req != null ? req.days() : null, req != null ? req.reason() : "商机立项通过"));
    }

    @PostMapping("/orders/{id}/final-settle")
    @SaCheckPermission("order:adjust")
    public R<Map<String, Object>> finalSettleOrder(@PathVariable Long id, @RequestBody FinalSettleReq req) {
        return R.ok(orderService.finalSettleProjectOrder(id, req.finalActualCost(), req.reason()));
    }

    @GetMapping("/incentives/ranks")
    @SaCheckPermission("dashboard:admin")
    public R<List<PartnerRankConfig>> listRanks() {
        return R.ok(incentiveService.listRanks());
    }

    @PostMapping("/incentives/ranks")
    @SaCheckPermission("rule:manage")
    public R<PartnerRankConfig> saveRank(@RequestBody PartnerRankConfig req) {
        return R.ok(incentiveService.saveRankConfig(req));
    }

    @GetMapping("/incentives/tier-rules")
    @SaCheckPermission("dashboard:admin")
    public R<List<TierBonusRule>> listTierRules() {
        return R.ok(incentiveService.listTierRules());
    }

    @PostMapping("/partners/{id}/referrer")
    @SaCheckPermission("partner:manage")
    public R<Partner> bindReferrer(@PathVariable Long id, @RequestBody BindReferrerReq req) {
        return R.ok(incentiveService.bindReferrer(id, req.referrerPartnerId(), req.validMonths()));
    }

    @PostMapping("/incentives/tier-bonus/run")
    @SaCheckPermission("settlement:approve")
    public R<Map<String, Object>> runTierBonus(@RequestBody(required = false) RunTierBonusReq req) {
        return R.ok(incentiveService.runMonthlyTierBonus(req != null ? req.yearMonth() : null));
    }

    // --- Reconciliation, Audit & Settings ---
    @GetMapping("/reconciliation")
    @SaCheckPermission("reconciliation:view")
    public R<Map<String, Object>> reconciliation() {
        return R.ok(ledgerService.reconcileAll());
    }

    @GetMapping("/reconciliation/journals")
    @SaCheckPermission("reconciliation:view")
    public R<List<Map<String, Object>>> reconciliationJournals(
            @RequestParam(required = false) Long partnerId,
            @RequestParam(required = false) String eventType) {
        return R.ok(ledgerService.listJournalsWithEntries(partnerId, eventType));
    }

    @PostMapping("/reconciliation/journals/{journalId}/mark")
    @SaCheckPermission("reconciliation:view")
    public R<JournalReconcileMark> markJournalReconciled(@PathVariable Long journalId,
                                                         @RequestBody MarkReconcileReq req) {
        return R.ok(ledgerService.markReconciled(journalId, req.reconciledFlag(), req.remark()));
    }

    @GetMapping("/audit-logs")
    @SaCheckPermission("audit:view")
    public R<List<BusinessAudit>> auditLogs() {
        return R.ok(auditMapper.selectList(new LambdaQueryWrapper<BusinessAudit>()
                .orderByDesc(BusinessAudit::getOccurredAt).last("LIMIT 100")));
    }

    @GetMapping("/settings")
    @SaCheckPermission("settings:manage")
    public R<List<SystemConfig>> getSettings() {
        return R.ok(configMapper.selectList(null));
    }

    @PutMapping("/settings")
    @SaCheckPermission("settings:manage")
    public R<Void> updateSettings(@RequestBody Map<String, String> updates) {
        for (Map.Entry<String, String> e : updates.entrySet()) {
            SystemConfig cfg = configMapper.selectById(e.getKey());
            if (cfg == null) {
                cfg = new SystemConfig();
                cfg.setConfigKey(e.getKey());
                cfg.setConfigValue(e.getValue());
                configMapper.insert(cfg);
            } else {
                cfg.setConfigValue(e.getValue());
                configMapper.updateById(cfg);
            }
        }
        return R.ok();
    }
}
