package com.ejet.partner.integration.controller;

import com.ejet.partner.common.R;
import com.ejet.partner.integration.service.ErpWebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/integrations/erp")
@RequiredArgsConstructor
public class ErpWebhookController {
    private final ErpWebhookService erpWebhookService;
    private final ObjectMapper objectMapper;

    @PostMapping("/orders/sync")
    public R<Map<String, Object>> syncOrder(
            @RequestHeader(value = "X-EJET-Signature", required = false) String signature,
            @RequestBody String rawBody) throws Exception {
        erpWebhookService.verifySignature(rawBody, signature);
        ErpWebhookService.ErpOrderSyncReq req = objectMapper.readValue(rawBody, ErpWebhookService.ErpOrderSyncReq.class);
        return R.ok(erpWebhookService.syncConfirmedOrder(req, rawBody));
    }

    @PostMapping("/receipts/sync")
    public R<Map<String, Object>> syncReceipt(
            @RequestHeader(value = "X-EJET-Signature", required = false) String signature,
            @RequestBody String rawBody) throws Exception {
        erpWebhookService.verifySignature(rawBody, signature);
        ErpWebhookService.ErpReceiptSyncReq req = objectMapper.readValue(rawBody, ErpWebhookService.ErpReceiptSyncReq.class);
        return R.ok(erpWebhookService.syncConfirmedReceipt(req, rawBody));
    }
}
