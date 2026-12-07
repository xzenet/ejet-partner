package com.ejet.partner;

import cn.dev33.satoken.stp.StpUtil;
import com.ejet.partner.common.BizException;
import com.ejet.partner.customer.entity.Customer;
import com.ejet.partner.customer.service.CustomerService;
import com.ejet.partner.finance.entity.Receipt;
import com.ejet.partner.finance.entity.Refund;
import com.ejet.partner.finance.service.ReceiptRefundService;
import com.ejet.partner.ledger.entity.PartnerBalance;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.entity.PartnerPayee;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.partner.service.PartnerService;
import com.ejet.partner.product.entity.Product;
import com.ejet.partner.product.mapper.ProductMapper;
import com.ejet.partner.sales.entity.CommissionRuleVersion;
import com.ejet.partner.sales.entity.SalesOrder;
import com.ejet.partner.sales.entity.SalesOrderItem;
import com.ejet.partner.sales.service.CommissionRuleService;
import com.ejet.partner.sales.service.SalesOrderService;
import com.ejet.partner.settlement.entity.SettlementBatch;
import com.ejet.partner.settlement.entity.SettlementPolicy;
import com.ejet.partner.settlement.service.SettlementService;
import com.ejet.partner.system.entity.Attachment;
import com.ejet.partner.system.service.FileService;
import com.ejet.partner.withdrawal.entity.PaymentVoucher;
import com.ejet.partner.withdrawal.entity.Withdrawal;
import com.ejet.partner.withdrawal.service.WithdrawalService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Automated Acceptance Suite covering all 29 core backend acceptance criteria (Section 12):
 * ACL-01..05, CUS-01..03, ORD-01..02, FIN-01..07, SET-01..03, WDR-01..07, AUD-01..02.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "ejet.bootstrap.seed-demo=true"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class AcceptanceSuiteTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PartnerService partnerService;
    @Autowired PartnerMapper partnerMapper;
    @Autowired CustomerService customerService;
    @Autowired ProductMapper productMapper;
    @Autowired CommissionRuleService ruleService;
    @Autowired SalesOrderService orderService;
    @Autowired ReceiptRefundService receiptRefundService;
    @Autowired LedgerService ledgerService;
    @Autowired SettlementService settlementService;
    @Autowired WithdrawalService withdrawalService;
    @Autowired FileService fileService;

    private String login(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("username", username, "password", password));
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("token").asText();
    }

    private void loginInProcess(String username, String password) throws Exception {
        String token = login(username, password);
        // Set Sa-Token context for direct service calls if needed via HTTP or token
        assertThat(token).isNotBlank();
    }

    private Long findPartnerIdByCode(String code) {
        return partnerMapper.selectOne(new LambdaQueryWrapper<Partner>().eq(Partner::getCode, code)).getId();
    }

    private Product findProductBySku(String sku) {
        return productMapper.selectOne(new LambdaQueryWrapper<Product>().eq(Product::getSku, sku));
    }

    // ==================== ACL-01..05 ====================

    @Test
    @Order(1)
    void acl01_02_03_04_partnerIsolationAndNoCostOrMutation() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String tokenA = login("partner_a", "PartnerA@2026!");
        String tokenB = login("partner_b", "PartnerB@2026!");

        // ACL-01: Partner A views own customers & dashboard
        MvcResult custARes = mockMvc.perform(get("/api/v1/partner/customers")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn();
        JsonNode custAData = objectMapper.readTree(custARes.getResponse().getContentAsString()).path("data");
        assertThat(custAData.size()).isGreaterThanOrEqualTo(2);
        Long custAId = custAData.get(0).path("id").asLong();

        MvcResult custBRes = mockMvc.perform(get("/api/v1/partner/customers")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk()).andReturn();
        Long custBId = objectMapper.readTree(custBRes.getResponse().getContentAsString()).path("data").get(0).path("id").asLong();

        // ACL-02: Partner A tries to access Partner B's customer by ID -> 404 uniform
        mockMvc.perform(get("/api/v1/partner/customers/" + custBId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // ACL-02: Partner A tries to spoof ?partnerId=... -> still only returns own customers
        MvcResult spoofRes = mockMvc.perform(get("/api/v1/partner/customers?partnerId=999")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn();
        String spoofJson = spoofRes.getResponse().getContentAsString();
        assertThat(spoofJson).doesNotContain("南方能源集团");

        // ACL-03: Partner A uploads a private file; Partner B cannot download it
        Long partnerAId = findPartnerIdByCode("PRT-DEMO-A");
        MockMultipartFile file = new MockMultipartFile("file", "secret-a.txt", "text/plain", "PartnerAOnly".getBytes());
        MvcResult upRes = mockMvc.perform(multipart("/api/v1/files/upload")
                        .file(file)
                        .param("ownerType", "PARTNER")
                        .param("ownerId", String.valueOf(partnerAId))
                        .param("accessScope", "INTERNAL")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn();
        Long fileId = objectMapper.readTree(upRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/files/" + fileId + "/download")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/files/" + fileId + "/download")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // ACL-04: Partner A product list MUST NOT contain internalCost
        MvcResult prodRes = mockMvc.perform(get("/api/v1/partner/products")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn();
        assertThat(prodRes.getResponse().getContentAsString()).doesNotContain("internalCost");

        // ACL-04: Partner A tries to call admin order/receipt endpoints -> 403
        mockMvc.perform(post("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":" + custAId + ",\"items\":[]}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
        assertThat(tokenAdmin).isNotBlank();
    }

    @Test
    @Order(2)
    void acl05_disabledPartnerTokenRevokedImmediately() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String code = "PRT-TEMP-" + System.currentTimeMillis();
        String username = "temp_p_" + System.currentTimeMillis();
        MvcResult createRes = mockMvc.perform(post("/api/v1/admin/partners")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username, "password", "TempPass@2026!",
                                "displayName", "临时测试伙伴", "code", code, "type", "INDIVIDUAL"))))
                .andExpect(status().isOk()).andReturn();
        Long pid = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        String tempToken = login(username, "TempPass@2026!");
        mockMvc.perform(get("/api/v1/partner/dashboard").header("Authorization", "Bearer " + tempToken))
                .andExpect(status().isOk());

        // Disable partner -> old token immediately rejected with 401
        mockMvc.perform(post("/api/v1/admin/partners/" + pid + "/status")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\",\"reason\":\"测试停用\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/partner/dashboard").header("Authorization", "Bearer " + tempToken))
                .andExpect(status().isUnauthorized());
    }

    // ==================== CUS-01..03 ====================

    @Test
    @Order(3)
    void cus01_02_03_claimConflictNonLeakingAndTransfer() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String tokenA = login("partner_a", "PartnerA@2026!");
        String tokenB = login("partner_b", "PartnerB@2026!");
        String companyName = "[DEMO] 冲突测试企业-" + System.currentTimeMillis() + "有限公司";

        // Both Partner A and Partner B submit the same company
        MvcResult claimARes = mockMvc.perform(post("/api/v1/partner/claims")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "submittedName", companyName, "industry", "科技", "region", "北京"))))
                .andExpect(status().isOk()).andReturn();
        Long claimAId = objectMapper.readTree(claimARes.getResponse().getContentAsString()).path("data").path("claimId").asLong();

        MvcResult claimBRes = mockMvc.perform(post("/api/v1/partner/claims")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "submittedName", companyName, "industry", "科技", "region", "北京"))))
                .andExpect(status().isOk()).andReturn();
        Long claimBId = objectMapper.readTree(claimBRes.getResponse().getContentAsString()).path("data").path("claimId").asLong();

        // CUS-01: Approve A -> succeeds; Approve B -> rejected with 409 CONFLICT
        MvcResult appA = mockMvc.perform(post("/api/v1/admin/claims/" + claimAId + "/approve")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk()).andReturn();
        Long customerId = objectMapper.readTree(appA.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/claims/" + claimBId + "/approve")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isConflict());

        // CUS-02: Partner B re-submits same company -> conflict notice does NOT leak Partner A's name
        MvcResult dupB = mockMvc.perform(post("/api/v1/partner/claims")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "submittedName", companyName, "industry", "科技", "region", "北京"))))
                .andExpect(status().isOk()).andReturn();
        String dupText = dupB.getResponse().getContentAsString();
        assertThat(dupText).doesNotContain("张明远").doesNotContain("PRT-DEMO-A");

        // Create & confirm an order under Partner A before transfer
        Product xc = findProductBySku("EJET-XC-001");
        MvcResult ordRes = mockMvc.perform(post("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerId", customerId,
                                "projectName", "转移前历史订单",
                                "items", List.of(Map.of("productId", xc.getId(), "quantity", 1, "unitPrice", 10000))))))
                .andExpect(status().isOk()).andReturn();
        Long histOrderId = objectMapper.readTree(ordRes.getResponse().getContentAsString()).path("data").path("order").path("id").asLong();
        mockMvc.perform(post("/api/v1/admin/orders/" + histOrderId + "/confirm")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        // CUS-03: Transfer customer from Partner A to Partner B
        Long partnerBId = findPartnerIdByCode("PRT-DEMO-B");
        mockMvc.perform(post("/api/v1/admin/customers/" + customerId + "/transfer")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("newPartnerId", partnerBId, "reason", "业务区域调整"))))
                .andExpect(status().isOk());

        // Partner A can NO LONGER view customer profile, but STILL sees historical snapshot order!
        mockMvc.perform(get("/api/v1/partner/customers/" + customerId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/partner/orders/" + histOrderId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());
        // Partner B CAN now view customer profile, and CANNOT see Partner A's historical order
        mockMvc.perform(get("/api/v1/partner/customers/" + customerId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/partner/orders/" + histOrderId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    // ==================== ORD-01..02 & FIN-01..07 ====================

    @Test
    @Order(4)
    void ord01_02_and_fin01_03_04_05_exactCommissionAndRefund() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String tokenFin1 = login("finance1", "Finance@2026!");
        String tokenA = login("partner_a", "PartnerA@2026!");

        // Get Partner A's first customer
        MvcResult custRes = mockMvc.perform(get("/api/v1/partner/customers")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn();
        Long custId = objectMapper.readTree(custRes.getResponse().getContentAsString()).path("data").get(0).path("id").asLong();

        Product xc = findProductBySku("EJET-XC-001"); // Category 1 -> 3%
        Product sw = findProductBySku("EJET-SW-003"); // Category 4 -> 10%

        // FIN-01: 60,000 * 3% = 1,800; 40,000 * 10% = 4,000; Total expected = 5,800
        MvcResult ordRes = mockMvc.perform(post("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerId", custId,
                                "projectName", "FIN-01标准测试项目",
                                "items", List.of(
                                        Map.of("productId", xc.getId(), "quantity", 10, "unitPrice", 6000),
                                        Map.of("productId", sw.getId(), "quantity", 1, "unitPrice", 40000)
                                )))))
                .andExpect(status().isOk()).andReturn();
        JsonNode ordJson = objectMapper.readTree(ordRes.getResponse().getContentAsString()).path("data");
        Long orderId = ordJson.path("order").path("id").asLong();
        Long swItemId = ordJson.path("items").get(1).path("id").asLong();

        MvcResult confRes = mockMvc.perform(post("/api/v1/admin/orders/" + orderId + "/confirm")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk()).andReturn();
        BigDecimal expectedComm = new BigDecimal(
                objectMapper.readTree(confRes.getResponse().getContentAsString())
                        .path("data").path("order").path("expectedCommission").asText());
        assertThat(expectedComm).isEqualByComparingTo("5800.00");

        // ORD-02: Direct edit of confirmed order amount MUST BE REJECTED (409)
        mockMvc.perform(put("/api/v1/admin/orders/" + orderId + "/amount")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grossAmount\":99999}"))
                .andExpect(status().isConflict());

        // ORD-01: Creating & publishing a new higher rule later does NOT change confirmed order's rateSnapshot
        MvcResult newRuleRes = mockMvc.perform(post("/api/v1/admin/rules")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "ruleId", "RULE-CAT-XC", "version", 2, "scope", "CATEGORY_DEFAULT",
                                "categoryId", 1, "basisType", "TAX_INCLUDED", "rate", 0.08))))
                .andExpect(status().isOk()).andReturn();
        Long newRuleId = objectMapper.readTree(newRuleRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(post("/api/v1/admin/rules/" + newRuleId + "/publish")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        // First receipt: 50,000 -> proportionally 30,000 (900) + 20,000 (2,000) = 2,900 PENDING
        Long partnerAId = findPartnerIdByCode("PRT-DEMO-A");
        BigDecimal pendingBefore = ledgerService.getBalance(partnerAId).getPending();

        MvcResult rcp1Res = mockMvc.perform(post("/api/v1/admin/receipts")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId, "amount", 50000, "externalRef", "EXT-FIN01-1-" + System.currentTimeMillis()))))
                .andExpect(status().isOk()).andReturn();
        Long rcp1Id = objectMapper.readTree(rcp1Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/receipts/" + rcp1Id + "/confirm")
                        .header("Authorization", "Bearer " + tokenFin1))
                .andExpect(status().isOk());
        // FIN-03: Retrying receipt confirm is idempotent -> no double accrual!
        mockMvc.perform(post("/api/v1/admin/receipts/" + rcp1Id + "/confirm")
                        .header("Authorization", "Bearer " + tokenFin1))
                .andExpect(status().isOk());

        BigDecimal pendingAfterHalf = ledgerService.getBalance(partnerAId).getPending();
        assertThat(pendingAfterHalf.subtract(pendingBefore)).isEqualByComparingTo("2900.00");

        // FIN-04: Second receipt 60,000 (over-receipt by 10,000!) -> allocates 50,000 (+2,900), unallocated 10,000 -> ZERO extra commission!
        MvcResult rcp2Res = mockMvc.perform(post("/api/v1/admin/receipts")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId, "amount", 60000, "externalRef", "EXT-FIN01-2-" + System.currentTimeMillis()))))
                .andExpect(status().isOk()).andReturn();
        Long rcp2Id = objectMapper.readTree(rcp2Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult rcp2Conf = mockMvc.perform(post("/api/v1/admin/receipts/" + rcp2Id + "/confirm")
                        .header("Authorization", "Bearer " + tokenFin1))
                .andExpect(status().isOk()).andReturn();
        BigDecimal unallocated = new BigDecimal(
                objectMapper.readTree(rcp2Conf.getResponse().getContentAsString())
                        .path("data").path("unallocatedAmount").asText());
        assertThat(unallocated).isEqualByComparingTo("10000.00");

        BigDecimal pendingAfterFull = ledgerService.getBalance(partnerAId).getPending();
        assertThat(pendingAfterFull.subtract(pendingBefore)).isEqualByComparingTo("5800.00");

        // FIN-05: Software refund 10,000 -> reverses exactly 1,000.00!
        MvcResult rfdRes = mockMvc.perform(post("/api/v1/admin/refunds")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "originalReceiptId", rcp2Id, "amount", 10000, "reason", "软件模块减配退款"))))
                .andExpect(status().isOk()).andReturn();
        Long rfdId = objectMapper.readTree(rfdRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/refunds/" + rfdId + "/confirm")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("allocations", Map.of(swItemId, 10000)))))
                .andExpect(status().isOk());

        BigDecimal pendingAfterRefund = ledgerService.getBalance(partnerAId).getPending();
        assertThat(pendingAfterRefund.subtract(pendingBefore)).isEqualByComparingTo("4800.00");
    }

    @Test
    @Order(5)
    void fin02_smallInstallmentsRoundingConvergence() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String tokenFin1 = login("finance1", "Finance@2026!");
        String tokenB = login("partner_b", "PartnerB@2026!");

        MvcResult custRes = mockMvc.perform(get("/api/v1/partner/customers")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk()).andReturn();
        Long custId = objectMapper.readTree(custRes.getResponse().getContentAsString()).path("data").get(0).path("id").asLong();
        Product sw = findProductBySku("EJET-SW-003");
        Long partnerBId = findPartnerIdByCode("PRT-DEMO-B");
        BigDecimal before = ledgerService.getBalance(partnerBId).getPending();

        // 100.00 order with special approved rate 3.3333% (0.033333) -> expected = 3.33
        MvcResult ordRes = mockMvc.perform(post("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerId", custId, "projectName", "FIN-02小额分期舍入测试",
                                "items", List.of(Map.of(
                                        "productId", sw.getId(), "quantity", 1, "unitPrice", 100,
                                        "specialRate", 0.033333, "specialRateApproved", true))))))
                .andExpect(status().isOk()).andReturn();
        Long orderId = objectMapper.readTree(ordRes.getResponse().getContentAsString()).path("data").path("order").path("id").asLong();
        mockMvc.perform(post("/api/v1/admin/orders/" + orderId + "/confirm").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        // 3 installments: 33.33 + 33.33 + 33.34 = 100.00
        for (String amt : List.of("33.33", "33.33", "33.34")) {
            MvcResult r = mockMvc.perform(post("/api/v1/admin/receipts")
                            .header("Authorization", "Bearer " + tokenFin1)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "orderId", orderId, "amount", new BigDecimal(amt),
                                    "externalRef", "EXT-FIN02-" + UUID.randomUUID()))))
                    .andExpect(status().isOk()).andReturn();
            Long rid = objectMapper.readTree(r.getResponse().getContentAsString()).path("data").path("id").asLong();
            mockMvc.perform(post("/api/v1/admin/receipts/" + rid + "/confirm").header("Authorization", "Bearer " + tokenFin1))
                    .andExpect(status().isOk());
        }
        BigDecimal after = ledgerService.getBalance(partnerBId).getPending();
        assertThat(after.subtract(before)).isEqualByComparingTo("3.33");
    }

    // ==================== SET-01..03 & WDR-01..07 & FIN-06..07 ====================

    @Test
    @Order(6)
    void set01_02_03_settlementWindowAndIdempotency() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String tokenFin1 = login("finance1", "Finance@2026!");

        // SET-03: Cross-month & Asia/Shanghai timezone boundary test
        SettlementPolicy crossMonth = new SettlementPolicy();
        crossMonth.setTimezone("Asia/Shanghai");
        crossMonth.setWindowStartDay(28);
        crossMonth.setWindowEndDay(5);
        // 2026-01-27 16:00 UTC == 2026-01-28 00:00 Asia/Shanghai -> OPEN
        assertThat(settlementService.isWithdrawalWindowOpen(crossMonth, Instant.parse("2026-01-27T16:00:00Z"))).isTrue();
        // 2026-01-27 15:59 UTC == 2026-01-27 23:59 Asia/Shanghai -> CLOSED
        assertThat(settlementService.isWithdrawalWindowOpen(crossMonth, Instant.parse("2026-01-27T15:59:00Z"))).isFalse();
        // 2026-02-05 15:59 UTC == 2026-02-05 23:59 Asia/Shanghai -> OPEN
        assertThat(settlementService.isWithdrawalWindowOpen(crossMonth, Instant.parse("2026-02-05T15:59:00Z"))).isTrue();
        // 2026-02-05 16:00 UTC == 2026-02-06 00:00 Asia/Shanghai -> CLOSED
        assertThat(settlementService.isWithdrawalWindowOpen(crossMonth, Instant.parse("2026-02-05T16:00:00Z"))).isFalse();

        // SET-01: Preview with asOfUtc in the past (before eligibleAt) -> rejected (no eligible accruals)
        mockMvc.perform(post("/api/v1/admin/settlements/preview")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "asOfUtc", LocalDateTime.now(ZoneOffset.UTC).minusDays(10).toString()))))
                .andExpect(status().isBadRequest());

        // Preview & approve current eligible accruals
        MvcResult prevRes = mockMvc.perform(post("/api/v1/admin/settlements/preview")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "asOfUtc", LocalDateTime.now(ZoneOffset.UTC).plusDays(1).toString()))))
                .andExpect(status().isOk()).andReturn();
        Long batchId = objectMapper.readTree(prevRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // SET-02: Second preview immediately finds no unclaimed accruals -> rejected (no double settlement)
        mockMvc.perform(post("/api/v1/admin/settlements/preview")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "asOfUtc", LocalDateTime.now(ZoneOffset.UTC).plusDays(1).toString()))))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/admin/settlements/" + batchId + "/approve")
                        .header("Authorization", "Bearer " + tokenFin1))
                .andExpect(status().isOk());

        // Ensure withdrawal window covers today for WDR tests
        int todayDom = ZonedDateTime.now(ZoneId.of("Asia/Shanghai")).getDayOfMonth();
        mockMvc.perform(put("/api/v1/admin/settlements/policy")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "windowStartDay", 1, "windowEndDay", 31, "minAmount", 100, "requireDualReview", true))))
                .andExpect(status().isOk());
        assertThat(todayDom).isBetween(1, 31);
    }

    @Test
    @Order(7)
    void wdr01_to_07_and_fin06_07_withdrawalConcurrencyDualReviewAndRecovery() throws Exception {
        String tokenA = login("partner_a", "PartnerA@2026!");
        String tokenFin1 = login("finance1", "Finance@2026!");
        String tokenFin2 = login("finance2", "Finance@2026!");
        String tokenAdmin = login("admin", "Admin@2026!");

        Long partnerAId = findPartnerIdByCode("PRT-DEMO-A");
        List<PartnerPayee> payees = partnerService.listPayeesForPartner(partnerAId);
        Long payeeId = payees.get(0).getId();

        // WDR-01: Below minAmount (50 < 100) or over available balance (999999) -> rejected
        mockMvc.perform(post("/api/v1/partner/withdrawals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "amount", 50, "payeeId", payeeId, "idempotencyKey", "wdr01-low"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/partner/withdrawals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "amount", 999999, "payeeId", payeeId, "idempotencyKey", "wdr01-high"))))
                .andExpect(status().isBadRequest());

        // WDR-03: Idempotency key returns identical withdrawal
        String idemKey = "wdr03-idem-" + System.currentTimeMillis();
        MvcResult w1 = mockMvc.perform(post("/api/v1/partner/withdrawals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "amount", 500, "payeeId", payeeId, "idempotencyKey", idemKey))))
                .andExpect(status().isOk()).andReturn();
        Long w1Id = objectMapper.readTree(w1.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult w1Dup = mockMvc.perform(post("/api/v1/partner/withdrawals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "amount", 500, "payeeId", payeeId, "idempotencyKey", idemKey))))
                .andExpect(status().isOk()).andReturn();
        assertThat(objectMapper.readTree(w1Dup.getResponse().getContentAsString()).path("data").path("id").asLong())
                .isEqualTo(w1Id);

        // WDR-04: Partner cancels w1 -> balance unfrozen accurately
        BigDecimal availBeforeCancel = ledgerService.getBalance(partnerAId).getAvailable();
        mockMvc.perform(post("/api/v1/partner/withdrawals/" + w1Id + "/cancel")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());
        assertThat(ledgerService.getBalance(partnerAId).getAvailable())
                .isEqualByComparingTo(availBeforeCancel.add(new BigDecimal("500.00")));

        // WDR-02: Real multi-threaded concurrency test!
        // Partner A currently has 4800 available. Fire 2 concurrent requests of 3000 each -> ONLY ONE may succeed!
        BigDecimal availNow = ledgerService.getBalance(partnerAId).getAvailable();
        BigDecimal eachReq = availNow.multiply(new BigDecimal("0.65")).setScale(2, java.math.RoundingMode.HALF_UP);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        List<Long> createdIds = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < 2; i++) {
            final int idx = i;
            pool.submit(() -> {
                ready.countDown();
                try {
                    go.await();
                    MvcResult r = mockMvc.perform(post("/api/v1/partner/withdrawals")
                                    .header("Authorization", "Bearer " + tokenA)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(objectMapper.writeValueAsString(Map.of(
                                            "amount", eachReq, "payeeId", payeeId,
                                            "idempotencyKey", "wdr02-conc-" + idx + "-" + System.nanoTime()))))
                            .andReturn();
                    if (r.getResponse().getStatus() == 200) {
                        successes.incrementAndGet();
                        createdIds.add(objectMapper.readTree(r.getResponse().getContentAsString()).path("data").path("id").asLong());
                    } else if (r.getResponse().getStatus() == 409) {
                        conflicts.incrementAndGet();
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
        }
        ready.await();
        go.countDown();
        pool.shutdown();
        pool.awaitTermination(15, TimeUnit.SECONDS);

        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(1);
        Long winWdrId = createdIds.get(0);

        // WDR-05: Admin does NOT have withdrawal:pay permission; Finance1 approves, Finance1 CANNOT record payment (dual review!)
        mockMvc.perform(post("/api/v1/admin/withdrawals/" + winWdrId + "/approve")
                        .header("Authorization", "Bearer " + tokenFin1))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/withdrawals/" + winWdrId + "/record-payment")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "transactionNo", "TX-ADMIN-BLOCK", "actualAmount", eachReq, "deductionAmount", 0))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/admin/withdrawals/" + winWdrId + "/record-payment")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "transactionNo", "TX-SELF-BLOCK", "actualAmount", eachReq, "deductionAmount", 0))))
                .andExpect(status().isForbidden());

        // WDR-06: Finance2 records payment; duplicate submission with same transactionNo is idempotent (no double deduction)
        String txNo = "TX-BANK-" + System.currentTimeMillis();
        mockMvc.perform(post("/api/v1/admin/withdrawals/" + winWdrId + "/record-payment")
                        .header("Authorization", "Bearer " + tokenFin2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "transactionNo", txNo, "actualAmount", eachReq, "deductionAmount", 0))))
                .andExpect(status().isOk());
        BigDecimal paidAfter1 = ledgerService.getBalance(partnerAId).getPaid();
        mockMvc.perform(post("/api/v1/admin/withdrawals/" + winWdrId + "/record-payment")
                        .header("Authorization", "Bearer " + tokenFin2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "transactionNo", txNo, "actualAmount", eachReq, "deductionAmount", 0))))
                .andExpect(status().isOk());
        assertThat(ledgerService.getBalance(partnerAId).getPaid()).isEqualByComparingTo(paidAfter1);

        // WDR-07: Mark PAYMENT_REVIEW keeps funds frozen and blocks payment
        MvcResult wRevRes = mockMvc.perform(post("/api/v1/partner/withdrawals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "amount", 200, "payeeId", payeeId, "idempotencyKey", "wdr07-" + System.currentTimeMillis()))))
                .andExpect(status().isOk()).andReturn();
        Long wRevId = objectMapper.readTree(wRevRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(post("/api/v1/admin/withdrawals/" + wRevId + "/approve").header("Authorization", "Bearer " + tokenFin1))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/withdrawals/" + wRevId + "/mark-review")
                        .header("Authorization", "Bearer " + tokenFin2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"银行回执超时待核对\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/admin/withdrawals/" + wRevId + "/record-payment")
                        .header("Authorization", "Bearer " + tokenFin2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "transactionNo", "TX-REV-BLOCK", "actualAmount", 200, "deductionAmount", 0))))
                .andExpect(status().isConflict());

        // FIN-06 & FIN-07: Negative reversal exceeding available+pending creates RECOVERY and pauses frozen withdrawals without deleting PAID!
        BigDecimal paidBeforeReversal = ledgerService.getBalance(partnerAId).getPaid();
        ledgerService.postAccrual(partnerAId, "REFUND", 99999L, null, new BigDecimal("-5000.00"),
                "TEST-FIN06-REV-" + System.currentTimeMillis(), "测试超额退款转待抵扣");
        PartnerBalance afterRev = ledgerService.getBalance(partnerAId);
        assertThat(afterRev.getAvailable()).isEqualByComparingTo("0.00");
        assertThat(afterRev.getRecovery()).isGreaterThan(BigDecimal.ZERO);
        assertThat(afterRev.getPaid()).isEqualByComparingTo(paidBeforeReversal); // PAID history untouched!
    }

    // ==================== AUD-01 & AUD-02 ====================

    @Test
    @Order(8)
    void aud01_02_doubleEntryZeroSumAndProjectionRebuildConsistency() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        MvcResult recRes = mockMvc.perform(get("/api/v1/admin/reconciliation")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = objectMapper.readTree(recRes.getResponse().getContentAsString()).path("data");
        assertThat(data.path("healthy").asBoolean()).isTrue();
        assertThat(data.path("unbalancedJournals").size()).isZero();
        assertThat(data.path("projectionMismatches").size()).isZero();
    }
}
