package com.ejet.partner.integration.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.CryptoService;
import com.ejet.partner.customer.entity.Customer;
import com.ejet.partner.customer.mapper.CustomerMapper;
import com.ejet.partner.finance.entity.Receipt;
import com.ejet.partner.finance.service.ReceiptRefundService;
import com.ejet.partner.integration.entity.ErpSyncLog;
import com.ejet.partner.integration.mapper.ErpSyncLogMapper;
import com.ejet.partner.product.entity.Product;
import com.ejet.partner.product.mapper.ProductMapper;
import com.ejet.partner.sales.entity.SalesOrder;
import com.ejet.partner.sales.service.SalesOrderService;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

/**
 * Signed, idempotent ERP / Inventory Webhook Sync Service (Phase 2 / V1.3).
 * Uses (sourceSystem, entityType, externalId, sourceVersion) UNIQUE constraint to prevent duplicate ingestion.
 */
@Service
@RequiredArgsConstructor
public class ErpWebhookService {
    private final ErpSyncLogMapper syncLogMapper;
    private final CustomerMapper customerMapper;
    private final ProductMapper productMapper;
    private final SalesOrderService orderService;
    private final ReceiptRefundService receiptRefundService;
    private final CryptoService cryptoService;
    private final AuditService auditService;

    public record ErpOrderItemPayload(String sku, BigDecimal quantity, BigDecimal unitPrice) {}
    public record ErpOrderSyncReq(
            String sourceSystem,
            String externalOrderId,
            Integer sourceVersion,
            String customerCode,
            String projectName,
            List<ErpOrderItemPayload> items
    ) {}
    public record ErpReceiptSyncReq(
            String sourceSystem,
            String externalReceiptId,
            Integer sourceVersion,
            String externalOrderId,
            BigDecimal amount,
            String externalRef
    ) {}

    public void verifySignature(String rawBody, String signatureHeader) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw BizException.unauthorized("缺少 Webhook 签名头 X-EJET-Signature");
        }
        String expected = cryptoService.hmacHex(rawBody);
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().toLowerCase().getBytes(StandardCharsets.UTF_8))) {
            throw BizException.unauthorized("Webhook HMAC 签名校验失败");
        }
    }

    @Transactional
    public Map<String, Object> syncConfirmedOrder(ErpOrderSyncReq req, String rawBody) {
        int ver = req.sourceVersion() == null ? 1 : req.sourceVersion();
        ErpSyncLog existing = findExisting(req.sourceSystem(), "ORDER", req.externalOrderId(), ver);
        if (existing != null) {
            return Map.of("duplicate", true, "localOrderId", existing.getLocalId(), "status", existing.getStatus());
        }

        Customer customer = customerMapper.selectOne(
                new LambdaQueryWrapper<Customer>().eq(Customer::getCustomerCode, req.customerCode()));
        if (customer == null) {
            throw BizException.notFound("未找到匹配客户编码: " + req.customerCode());
        }

        List<SalesOrderService.OrderItemRequest> itemReqs = new ArrayList<>();
        for (ErpOrderItemPayload it : req.items()) {
            Product prod = productMapper.selectOne(new LambdaQueryWrapper<Product>().eq(Product::getSku, it.sku()));
            if (prod == null) throw BizException.notFound("未找到匹配产品 SKU: " + it.sku());
            itemReqs.add(new SalesOrderService.OrderItemRequest(
                    prod.getId(), it.quantity(), it.unitPrice(), BigDecimal.ZERO, BigDecimal.ZERO, null, false));
        }

        Map<String, Object> draft = orderService.createDraftOrder(
                customer.getId(), req.projectName(), "ERP同步:" + req.sourceSystem() + "/" + req.externalOrderId(), false, itemReqs);
        SalesOrder order = (SalesOrder) draft.get("order");
        orderService.confirmOrder(order.getId());

        ErpSyncLog log = new ErpSyncLog();
        log.setSourceSystem(req.sourceSystem());
        log.setEntityType("ORDER");
        log.setExternalId(req.externalOrderId());
        log.setSourceVersion(ver);
        log.setLocalId(order.getId());
        log.setStatus("SUCCESS");
        log.setPayloadHash(cryptoService.hmacHex(rawBody));
        log.setProcessedAt(LocalDateTime.now(ZoneOffset.UTC));
        syncLogMapper.insert(log);

        auditService.recordAs(null, "erp_webhook", "ERP_ORDER_SYNC", "sales_order", order.getId(),
                null, Map.of("sourceSystem", req.sourceSystem(), "externalOrderId", req.externalOrderId()), "ERP订单同步并确认");
        return Map.of("duplicate", false, "localOrderId", order.getId(), "orderNo", order.getOrderNo());
    }

    @Transactional
    public Map<String, Object> syncConfirmedReceipt(ErpReceiptSyncReq req, String rawBody) {
        int ver = req.sourceVersion() == null ? 1 : req.sourceVersion();
        ErpSyncLog existing = findExisting(req.sourceSystem(), "RECEIPT", req.externalReceiptId(), ver);
        if (existing != null) {
            return Map.of("duplicate", true, "localReceiptId", existing.getLocalId(), "status", existing.getStatus());
        }

        ErpSyncLog orderLog = syncLogMapper.selectOne(new LambdaQueryWrapper<ErpSyncLog>()
                .eq(ErpSyncLog::getSourceSystem, req.sourceSystem())
                .eq(ErpSyncLog::getEntityType, "ORDER")
                .eq(ErpSyncLog::getExternalId, req.externalOrderId())
                .orderByDesc(ErpSyncLog::getSourceVersion)
                .last("LIMIT 1"));
        if (orderLog == null || orderLog.getLocalId() == null) {
            throw BizException.notFound("未找到已同步的外部订单: " + req.externalOrderId());
        }

        String extRef = (req.externalRef() == null || req.externalRef().isBlank())
                ? req.sourceSystem() + "-" + req.externalReceiptId()
                : req.externalRef();
        Receipt receipt = receiptRefundService.createReceipt(
                orderLog.getLocalId(), req.amount(), "ERP_SYNC", LocalDateTime.now(ZoneOffset.UTC), extRef, null);
        receiptRefundService.confirmReceipt(receipt.getId(), null);

        ErpSyncLog log = new ErpSyncLog();
        log.setSourceSystem(req.sourceSystem());
        log.setEntityType("RECEIPT");
        log.setExternalId(req.externalReceiptId());
        log.setSourceVersion(ver);
        log.setLocalId(receipt.getId());
        log.setStatus("SUCCESS");
        log.setPayloadHash(cryptoService.hmacHex(rawBody));
        log.setProcessedAt(LocalDateTime.now(ZoneOffset.UTC));
        syncLogMapper.insert(log);

        auditService.recordAs(null, "erp_webhook", "ERP_RECEIPT_SYNC", "receipt", receipt.getId(),
                null, Map.of("sourceSystem", req.sourceSystem(), "externalReceiptId", req.externalReceiptId(), "amount", req.amount()),
                "ERP回款同步并确认计佣");
        return Map.of("duplicate", false, "localReceiptId", receipt.getId(), "receiptNo", receipt.getReceiptNo());
    }

    private ErpSyncLog findExisting(String src, String type, String extId, int ver) {
        return syncLogMapper.selectOne(new LambdaQueryWrapper<ErpSyncLog>()
                .eq(ErpSyncLog::getSourceSystem, src)
                .eq(ErpSyncLog::getEntityType, type)
                .eq(ErpSyncLog::getExternalId, extId)
                .eq(ErpSyncLog::getSourceVersion, ver));
    }
}
