package com.ejet.partner;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.ejet.partner.product.entity.Product;
import com.ejet.partner.product.mapper.ProductMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Automated verification of V1.2 Compliant High-Incentive Engine:
 * 1) Strict 1-Level Mentor Service Fee compliance:
 *    - A refers B, B refers C -> when C closes & receives ¥200,000:
 *      - C gets full own commission (untouched!)
 *      - B gets 1.5% = ¥3,000 MENTOR_SERVICE_FEE from company SOURCE pool
 *      - A gets ¥0.00 (STRICTLY NO multi-level pyramid recursion!)
 * 2) Self-referral and circular referral blocked (400 / 409)
 * 3) Automatic Partner Rank upgrade (BRONZE -> SILVER at >= ¥200,000 received sales)
 * 4) Monthly Tier Sprint Bonus (TIER_BONUS) idempotent & zero-sum balanced
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "ejet.bootstrap.seed-demo=true"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class V12IncentiveTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PartnerMapper partnerMapper;
    @Autowired ProductMapper productMapper;
    @Autowired LedgerService ledgerService;

    private String login(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("username", username, "password", password));
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    private Long createPartner(String tokenAdmin, String suffix) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/admin/partners")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "v12_" + suffix,
                                "password", "PassV12@2026!",
                                "displayName", "激励测试伙伴-" + suffix,
                                "code", "PRT-V12-" + suffix,
                                "type", "INDIVIDUAL"))))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    @Test
    @Order(1)
    void strictOneLevelMentorFeeRankUpgradeAndTierSprintBonus() throws Exception {
        String tokenAdmin = login("admin", "Admin@2026!");
        String tokenFin1 = login("finance1", "Finance@2026!");
        String ts = String.valueOf(System.currentTimeMillis()).substring(7);

        // Create 3 isolated partners: A -> B -> C
        Long idA = createPartner(tokenAdmin, "A" + ts);
        Long idB = createPartner(tokenAdmin, "B" + ts);
        Long idC = createPartner(tokenAdmin, "C" + ts);

        // Guardrails: self-referral rejected (400)
        mockMvc.perform(post("/api/v1/admin/partners/" + idA + "/referrer")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("referrerPartnerId", idA))))
                .andExpect(status().isBadRequest());

        // Bind A -> B (B's referrer is A)
        mockMvc.perform(post("/api/v1/admin/partners/" + idB + "/referrer")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("referrerPartnerId", idA, "validMonths", 12))))
                .andExpect(status().isOk());

        // Guardrails: circular referral B -> A rejected (409)
        mockMvc.perform(post("/api/v1/admin/partners/" + idA + "/referrer")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("referrerPartnerId", idB))))
                .andExpect(status().isConflict());

        // Bind B -> C (C's referrer is B)
        mockMvc.perform(post("/api/v1/admin/partners/" + idC + "/referrer")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("referrerPartnerId", idB, "validMonths", 12))))
                .andExpect(status().isOk());

        // C submits & gets approved a customer, then closes a ¥200,000 software order (10% = ¥20,000)
        String tokenC = login("v12_C" + ts, "PassV12@2026!");
        MvcResult claimRes = mockMvc.perform(post("/api/v1/partner/claims")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("submittedName", "[DEMO] 激励测试大客户-" + ts, "region", "上海"))))
                .andExpect(status().isOk()).andReturn();
        Long claimId = objectMapper.readTree(claimRes.getResponse().getContentAsString()).path("data").path("claimId").asLong();
        MvcResult appRes = mockMvc.perform(post("/api/v1/admin/claims/" + claimId + "/approve")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk()).andReturn();
        Long custId = objectMapper.readTree(appRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        Product sw = productMapper.selectOne(new LambdaQueryWrapper<Product>().eq(Product::getSku, "EJET-SW-003"));
        MvcResult ordRes = mockMvc.perform(post("/api/v1/admin/orders")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "customerId", custId, "projectName", "V1.2激励体系验证项目",
                                "items", List.of(Map.of("productId", sw.getId(), "quantity", 5, "unitPrice", 40000))))))
                .andExpect(status().isOk()).andReturn();
        Long orderId = objectMapper.readTree(ordRes.getResponse().getContentAsString()).path("data").path("order").path("id").asLong();
        mockMvc.perform(post("/api/v1/admin/orders/" + orderId + "/confirm").header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        // Finance confirms full ¥200,000 receipt
        MvcResult rcpRes = mockMvc.perform(post("/api/v1/admin/receipts")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "orderId", orderId, "amount", 200000, "externalRef", "EXT-V12-" + ts))))
                .andExpect(status().isOk()).andReturn();
        Long rcpId = objectMapper.readTree(rcpRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(post("/api/v1/admin/receipts/" + rcpId + "/confirm").header("Authorization", "Bearer " + tokenFin1))
                .andExpect(status().isOk());

        // Verify STRICT 1-LEVEL COMPLIANCE:
        // C gets full ¥20,000.00 (10%), untouched!
        assertThat(ledgerService.getBalance(idC).getPending()).isEqualByComparingTo("20000.00");
        // B (direct 1-level referrer) gets 1.5% of ¥200,000 = ¥3,000.00 MENTOR_SERVICE_FEE from company pool!
        assertThat(ledgerService.getBalance(idB).getPending()).isEqualByComparingTo("3000.00");
        // A (2-level grand-referrer) MUST get ¥0.00 (strictly no multi-level pyramid!)
        assertThat(ledgerService.getBalance(idA).getPending()).isEqualByComparingTo("0.00");

        // Verify automatic rank upgrade for C: ¥200,000 >= ¥200,000 -> SILVER!
        Partner pC = partnerMapper.selectById(idC);
        assertThat(pC.getRankCode()).isEqualTo("SILVER");

        // Verify Partner C incentive profile API
        MvcResult profRes = mockMvc.perform(get("/api/v1/partner/incentives")
                        .header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk()).andReturn();
        JsonNode prof = objectMapper.readTree(profRes.getResponse().getContentAsString()).path("data");
        assertThat(prof.path("currentRank").path("rankCode").asText()).isEqualTo("SILVER");
        assertThat(prof.path("nextRank").path("rankCode").asText()).isEqualTo("GOLD");

        // Run Monthly Tier Sprint Bonus (¥200,000 falls in 10万–30万 tier -> +1.0% = ¥2,000.00)
        String ym = YearMonth.now(ZoneOffset.UTC).toString();
        mockMvc.perform(post("/api/v1/admin/incentives/tier-bonus/run")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("yearMonth", ym))))
                .andExpect(status().isOk());
        assertThat(ledgerService.getBalance(idC).getPending()).isEqualByComparingTo("22000.00");

        // Re-running same month MUST be idempotent (no double payout!)
        mockMvc.perform(post("/api/v1/admin/incentives/tier-bonus/run")
                        .header("Authorization", "Bearer " + tokenFin1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("yearMonth", ym))))
                .andExpect(status().isOk());
        assertThat(ledgerService.getBalance(idC).getPending()).isEqualByComparingTo("22000.00");

        // Verify full double-entry ledger balance healthy == true
        assertThat(ledgerService.reconcileAll().get("healthy")).isEqualTo(true);
    }
}
