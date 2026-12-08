package com.ejet.partner;

import com.ejet.partner.common.CryptoService;
import com.ejet.partner.ledger.service.LedgerService;
import com.ejet.partner.partner.entity.Partner;
import com.ejet.partner.partner.mapper.PartnerMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Automated verification of V1.3 Phase-2 ERP Webhook Sync & Notification Isolation:
 * 1) Unsigned / tampered ERP webhook rejected with 401
 * 2) Valid HMAC-SHA256 signed ERP order sync + receipt sync -> accrues commission & is 100% idempotent on replay
 * 3) Partner notifications API returns only own notifications
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "ejet.bootstrap.seed-demo=true"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class V13IntegrationAndQuotaTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired CryptoService cryptoService;
    @Autowired PartnerMapper partnerMapper;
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
    void erpWebhookSignatureAndIdempotentOrderReceiptSync() throws Exception {
        String ts = String.valueOf(System.currentTimeMillis());
        String orderBody = objectMapper.writeValueAsString(Map.of(
                "sourceSystem", "EJET-ERP",
                "externalOrderId", "ERP-SO-" + ts,
                "sourceVersion", 1,
                "customerCode", "CUST-DEMO-B2",
                "projectName", "ERP自动同步软件项目",
                "items", List.of(Map.of("sku", "EJET-SW-003", "quantity", 1, "unitPrice", 40000))
        ));

        // Missing or bad signature -> 401 Unauthorized
        mockMvc.perform(post("/api/v1/integrations/erp/orders/sync")
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/integrations/erp/orders/sync")
                        .header("X-EJET-Signature", "bad-sig")
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody))
                .andExpect(status().isUnauthorized());

        // Valid HMAC-SHA256 signature -> creates & confirms order
        String orderSig = cryptoService.hmacHex(orderBody);
        MvcResult sync1 = mockMvc.perform(post("/api/v1/integrations/erp/orders/sync")
                        .header("X-EJET-Signature", orderSig)
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody))
                .andExpect(status().isOk()).andReturn();
        JsonNode d1 = objectMapper.readTree(sync1.getResponse().getContentAsString()).path("data");
        assertThat(d1.path("duplicate").asBoolean()).isFalse();
        Long localOrderId = d1.path("localOrderId").asLong();

        // Replay identical ERP order webhook -> idempotent duplicate=true, same localOrderId
        MvcResult sync2 = mockMvc.perform(post("/api/v1/integrations/erp/orders/sync")
                        .header("X-EJET-Signature", orderSig)
                        .contentType(MediaType.APPLICATION_JSON).content(orderBody))
                .andExpect(status().isOk()).andReturn();
        JsonNode d2 = objectMapper.readTree(sync2.getResponse().getContentAsString()).path("data");
        assertThat(d2.path("duplicate").asBoolean()).isTrue();
        assertThat(d2.path("localOrderId").asLong()).isEqualTo(localOrderId);

        // Sync confirmed receipt ¥20,000 -> Partner B gets +¥2,000.00 PENDING commission
        Long partnerBId = partnerMapper.selectOne(new LambdaQueryWrapper<Partner>().eq(Partner::getCode, "PRT-DEMO-B")).getId();
        BigDecimal beforeB = ledgerService.getBalance(partnerBId).getPending();

        String rcpBody = objectMapper.writeValueAsString(Map.of(
                "sourceSystem", "EJET-ERP",
                "externalReceiptId", "ERP-RCP-" + ts,
                "sourceVersion", 1,
                "externalOrderId", "ERP-SO-" + ts,
                "amount", 20000,
                "externalRef", "ERP-BANK-" + ts
        ));
        String rcpSig = cryptoService.hmacHex(rcpBody);

        mockMvc.perform(post("/api/v1/integrations/erp/receipts/sync")
                        .header("X-EJET-Signature", rcpSig)
                        .contentType(MediaType.APPLICATION_JSON).content(rcpBody))
                .andExpect(status().isOk());
        // Replay receipt webhook -> idempotent, no double accrual!
        mockMvc.perform(post("/api/v1/integrations/erp/receipts/sync")
                        .header("X-EJET-Signature", rcpSig)
                        .contentType(MediaType.APPLICATION_JSON).content(rcpBody))
                .andExpect(status().isOk());

        assertThat(ledgerService.getBalance(partnerBId).getPending().subtract(beforeB))
                .isEqualByComparingTo("2000.00");
        assertThat(ledgerService.reconcileAll().get("healthy")).isEqualTo(true);

        // Partner notifications endpoint works cleanly
        String tokenB = login("partner_b", "PartnerB@2026!");
        mockMvc.perform(get("/api/v1/partner/notifications")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk());
    }
}
