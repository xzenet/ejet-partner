package com.ejet.partner;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.customer.entity.CustomerAssignmentCurrent;
import com.ejet.partner.customer.mapper.CustomerAssignmentCurrentMapper;
import com.ejet.partner.customer.service.CustomerProtectionService;
import com.ejet.partner.ledger.entity.CommissionJournal;
import com.ejet.partner.ledger.mapper.CommissionJournalMapper;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.product.entity.Product;
import com.ejet.partner.product.mapper.ProductMapper;
import com.ejet.partner.sales.entity.CommissionRuleVersion;
import com.ejet.partner.sales.service.CommissionCalculator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Automated verification of V1.1 extensions:
 * 1) DB-level immutability guard triggers (UPDATE/DELETE forbidden on commission_journal & commission_entry)
 * 2) 4-Category differentiated commission calculator + margin red-line boundary cases
 * 3) Integration project final settlement adjustment (PROJECT_SETTLE_ADJ) with 0-sum double-entry ledger
 * 4) Customer protection lifecycle state machine (LEAD -> OPP -> DEAL_BOUND -> RENEW -> AUTO_RELEASE)
 * 5) Partner commission drill-down timeline (strictly redacted) & Finance reconcile mark (update-free)
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "ejet.bootstrap.seed-demo=true"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class V11ExtensionTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired CommissionCalculator calculator;
    @Autowired CustomerProtectionService protectionService;
    @Autowired CustomerAssignmentCurrentMapper assignmentCurrentMapper;
    @Autowired CommissionJournalMapper journalMapper;
    @Autowired ProductMapper productMapper;
    @Autowired LedgerService ledgerService;

    private String login(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("username", username, "password", password));
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    @Test
    @Order(1)
    void fourCategoryMarginRedLineBoundaryCases() {
        // Case 1: PC_HARDWARE below 5% margin red-line: 42,000 sales, 40,500 cost -> 1,500 profit (3.57% < 5%) -> 1500 * 25% * 0.5 = 187.50
        CommissionRuleVersion pcRule = new CommissionRuleVersion();
        pcRule.setCalcMode("GROSS_PROFIT_RATE");
        pcRule.setRate(new BigDecimal("0.250000"));
        pcRule.setMinMarginRate(new BigDecimal("0.050000"));
        pcRule.setBelowLineFactor(new BigDecimal("0.500000"));
        CommissionCalculator.CalcResult pcRes = calculator.calculate(pcRule, new BigDecimal("42000.00"), new BigDecimal("40500.00"));
        assertThat(pcRes.expectedCommission()).isEqualByComparingTo("187.50");
        assertThat(pcRes.redactedFormulaDesc()).doesNotContain("40500"); // Never leak internal cost

        // Case 2: CONSUMABLE fixed 8%: 10,000 -> 800.00
        CommissionRuleVersion consRule = new CommissionRuleVersion();
        consRule.setCalcMode("FIXED_RATE");
        consRule.setRate(new BigDecimal("0.080000"));
        CommissionCalculator.CalcResult consRes = calculator.calculate(consRule, new BigDecimal("10000.00"), new BigDecimal("7500.00"));
        assertThat(consRes.expectedCommission()).isEqualByComparingTo("800.00");

        // Case 3: SOFTWARE fixed 18%: 200,000 -> 36,000.00
        CommissionRuleVersion swRule = new CommissionRuleVersion();
        swRule.setCalcMode("FIXED_RATE");
        swRule.setRate(new BigDecimal("0.180000"));
        CommissionCalculator.CalcResult swRes = calculator.calculate(swRule, new BigDecimal("200000.00"), new BigDecimal("40000.00"));
        assertThat(swRes.expectedCommission()).isEqualByComparingTo("36000.00");

        // Case 4: INTEGRATION net profit below 15% red-line -> factor 0 -> 0.00
        CommissionRuleVersion intRule = new CommissionRuleVersion();
        intRule.setCalcMode("GROSS_PROFIT_RATE");
        intRule.setRate(new BigDecimal("0.300000"));
        intRule.setMinMarginRate(new BigDecimal("0.150000"));
        intRule.setBelowLineFactor(BigDecimal.ZERO);
        CommissionCalculator.CalcResult intZero = calculator.calculate(intRule, new BigDecimal("100000.00"), new BigDecimal("90000.00"));
        assertThat(intZero.expectedCommission()).isEqualByComparingTo("0.00");

        // Case 5: INTEGRATION budget 500,000 sales, 350,000 cost -> 150,000 profit (30% >= 15%) -> 45,000.00
        CommissionCalculator.CalcResult intOk = calculator.calculate(intRule, new BigDecimal("500000.00"), new BigDecimal("350000.00"));
        assertThat(intOk.expectedCommission()).isEqualByComparingTo("45000.00");
    }

    @Test
    @Order(2)
    void protectionLifecycleAndAutoRelease() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String tokenA = login("partner_a", "PartnerA@2026!");

        // Submit & approve a fresh customer claim -> LEAD_PROTECTED (30d)
        String name = "[DEMO] 保护期状态机测试单位-" + System.currentTimeMillis();
        MvcResult claimRes = mockMvc.perform(post("/api/v1/partner/claims")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("submittedName", name, "region", "南京市"))))
                .andExpect(status().isOk()).andReturn();
        Long claimId = objectMapper.readTree(claimRes.getResponse().getContentAsString()).path("data").path("claimId").asLong();

        MvcResult appRes = mockMvc.perform(post("/api/v1/admin/claims/" + claimId + "/approve")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk()).andReturn();
        Long custId = objectMapper.readTree(appRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        CustomerAssignmentCurrent cur = assignmentCurrentMapper.selectById(custId);
        assertThat(cur.getProtectionStage()).isEqualTo("LEAD_PROTECTED");
        assertThat(cur.getProtectionUntil()).isAfter(LocalDateTime.now(ZoneOffset.UTC).plusDays(28));

        // Promote to OPP_PROTECTED (180d)
        mockMvc.perform(post("/api/v1/admin/customers/" + custId + "/promote-opp")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"days\":180,\"reason\":\"立项材料完整\"}"))
                .andExpect(status().isOk());
        cur = assignmentCurrentMapper.selectById(custId);
        assertThat(cur.getProtectionStage()).isEqualTo("OPP_PROTECTED");

        // Renew protection twice -> succeeds; 3rd renewal -> 409 conflict
        mockMvc.perform(post("/api/v1/partner/customers/" + custId + "/renew")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"extendDays\":30,\"reason\":\"第一次续期\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/partner/customers/" + custId + "/renew")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"extendDays\":30,\"reason\":\"第二次续期\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/partner/customers/" + custId + "/renew")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"extendDays\":30,\"reason\":\"第三次超限\"}"))
                .andExpect(status().isConflict());

        // Simulate expiry & run autoReleaseExpired -> RELEASED
        cur = assignmentCurrentMapper.selectById(custId);
        cur.setProtectionUntil(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5));
        assignmentCurrentMapper.updateById(cur);

        int released = protectionService.autoReleaseExpired(LocalDateTime.now(ZoneOffset.UTC));
        assertThat(released).isGreaterThanOrEqualTo(1);
        cur = assignmentCurrentMapper.selectById(custId);
        assertThat(cur.getProtectionStage()).isEqualTo("RELEASED");
        assertThat(cur.getPartnerId()).isNull();
    }

    @Test
    @Order(3)
    void projectFinalSettleAdjustmentAndImmutabilityTriggers() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String tokenB = login("partner_b", "PartnerB@2026!");

        // Create & confirm an order for Partner B's customer, then run final-settle
        MvcResult custRes = mockMvc.perform(get("/api/v1/partner/customers")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk()).andReturn();
        Long custId = objectMapper.readTree(custRes.getResponse().getContentAsString()).path("data").get(0).path("id").asLong();
        Product ai = productMapper.selectOne(new LambdaQueryWrapper<Product>().eq(Product::getSku, "EJET-AI-004"));

        MvcResult ordRes = mockMvc.perform(post("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerId", custId, "projectName", "智慧机房集成项目决算测试",
                                "items", List.of(Map.of("productId", ai.getId(), "quantity", 1, "unitPrice", 500000))))))
                .andExpect(status().isOk()).andReturn();
        Long orderId = objectMapper.readTree(ordRes.getResponse().getContentAsString()).path("data").path("order").path("id").asLong();
        mockMvc.perform(post("/api/v1/admin/orders/" + orderId + "/confirm").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        // Verify customer automatically transitioned to DEAL_BOUND
        assertThat(assignmentCurrentMapper.selectById(custId).getProtectionStage()).isEqualTo("DEAL_BOUND");

        // Final settle with actual cost 380,000 -> posts PROJECT_SETTLE_ADJ journal
        mockMvc.perform(post("/api/v1/admin/orders/" + orderId + "/final-settle")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "finalActualCost", 380000, "reason", "竣工审计辅材增项调差"))))
                .andExpect(status().isOk());

        // Verify Partner timeline drill-down contains redacted formula and ZERO internalCost
        MvcResult tlRes = mockMvc.perform(get("/api/v1/partner/orders/" + orderId + "/timeline")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk()).andReturn();
        String tlJson = tlRes.getResponse().getContentAsString();
        assertThat(tlJson).contains("calcFormulaDesc");
        assertThat(tlJson).doesNotContain("internalCost").doesNotContain("380000");

        // Verify Finance reconciliation journals & update-free mark
        MvcResult jRes = mockMvc.perform(get("/api/v1/admin/reconciliation/journals")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk()).andReturn();
        JsonNode firstJournal = objectMapper.readTree(jRes.getResponse().getContentAsString()).path("data").get(0);
        assertThat(firstJournal.path("balanced").asBoolean()).isTrue();
        Long jId = firstJournal.path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/reconciliation/journals/" + jId + "/mark")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reconciledFlag\":1,\"remark\":\"财务已核对平衡\"}"))
                .andExpect(status().isOk());

        // CRITICAL: Verify MySQL BEFORE UPDATE & BEFORE DELETE triggers FORBID tampering with ledger!
        assertThatThrownBy(() -> jdbcTemplate.update("UPDATE commission_journal SET reason = 'hacked' WHERE id = ?", jId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("immutable");
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM commission_journal WHERE id = ?", jId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("immutable");

        Long entryId = jdbcTemplate.queryForObject("SELECT id FROM commission_entry WHERE journal_id = ? LIMIT 1", Long.class, jId);
        assertThatThrownBy(() -> jdbcTemplate.update("UPDATE commission_entry SET signed_amount = 99999 WHERE id = ?", entryId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("immutable");
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM commission_entry WHERE id = ?", entryId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("immutable");

        // Final full ledger balance check
        Map<String, Object> recon = ledgerService.reconcileAll();
        assertThat(recon.get("healthy")).isEqualTo(true);
    }
}
