package com.ejet.partner.sales.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.common.MoneyUtils;
import com.ejet.partner.customer.entity.Customer;
import com.ejet.partner.customer.entity.CustomerAssignmentCurrent;
import com.ejet.partner.customer.mapper.CustomerAssignmentCurrentMapper;
import com.ejet.partner.customer.mapper.CustomerMapper;
import com.ejet.partner.product.entity.Product;
import com.ejet.partner.product.mapper.ProductMapper;
import com.ejet.partner.sales.entity.CommissionRuleVersion;
import com.ejet.partner.sales.entity.OrderAdjustment;
import com.ejet.partner.sales.entity.SalesOrder;
import com.ejet.partner.sales.entity.SalesOrderItem;
import com.ejet.partner.sales.mapper.OrderAdjustmentMapper;
import com.ejet.partner.sales.mapper.SalesOrderItemMapper;
import com.ejet.partner.sales.mapper.SalesOrderMapper;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.service.AuditService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SalesOrderService {
    private final SalesOrderMapper orderMapper;
    private final SalesOrderItemMapper itemMapper;
    private final OrderAdjustmentMapper adjustmentMapper;
    private final CustomerMapper customerMapper;
    private final CustomerAssignmentCurrentMapper assignmentCurrentMapper;
    private final ProductMapper productMapper;
    private final CommissionRuleService ruleService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public record OrderItemRequest(
            Long productId,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discount,
            BigDecimal tax,
            BigDecimal specialRate,
            Boolean specialRateApproved
    ) {}

    @Transactional
    public Map<String, Object> createDraftOrder(Long customerId, String projectName, String internalRemark,
                                                Boolean zeroCommissionApproved, List<OrderItemRequest> items) {
        if (items == null || items.isEmpty()) {
            throw BizException.badRequest("订单明细不能为空");
        }
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null) throw BizException.notFound("客户不存在");

        Long actorId = SecurityUtils.currentUserId();
        SalesOrder order = new SalesOrder();
        order.setOrderNo("ORD-" + System.currentTimeMillis() + "-" + (100 + new Random().nextInt(900)));
        order.setCustomerId(customerId);
        order.setProjectName(projectName);
        order.setStatus("DRAFT");
        order.setDeliveryStatus("PENDING");
        order.setReceiptStatus("UNPAID");
        order.setZeroCommissionApproved(Boolean.TRUE.equals(zeroCommissionApproved));
        order.setGrossAmount(MoneyUtils.ZERO);
        order.setNetAmount(MoneyUtils.ZERO);
        order.setReceivedAmount(MoneyUtils.ZERO);
        order.setExpectedCommission(MoneyUtils.ZERO);
        order.setInternalRemark(internalRemark);
        order.setCreatedBy(actorId);
        orderMapper.insert(order);

        BigDecimal totalGross = MoneyUtils.ZERO;
        BigDecimal totalNet = MoneyUtils.ZERO;
        List<SalesOrderItem> savedItems = new ArrayList<>();

        for (OrderItemRequest req : items) {
            Product prod = productMapper.selectById(req.productId());
            if (prod == null) throw BizException.notFound("产品不存在: " + req.productId());
            BigDecimal qty = MoneyUtils.scale2(req.quantity());
            BigDecimal price = MoneyUtils.scale2(req.unitPrice() != null ? req.unitPrice() : prod.getExternalPrice());
            BigDecimal disc = MoneyUtils.scale2(req.discount());
            BigDecimal tax = MoneyUtils.scale2(req.tax());
            BigDecimal gross = MoneyUtils.scale2(qty.multiply(price).subtract(disc));
            if (gross.compareTo(BigDecimal.ZERO) < 0) {
                throw BizException.badRequest("订单行金额不能为负");
            }
            BigDecimal net = MoneyUtils.scale2(gross.subtract(tax));

            SalesOrderItem item = new SalesOrderItem();
            item.setOrderId(order.getId());
            item.setProductId(prod.getId());
            item.setProductSnapshot(toProductSnapshotJson(prod));
            item.setQuantity(qty);
            item.setUnitPrice(price);
            item.setDiscount(disc);
            item.setTax(tax);
            item.setGrossAmount(gross);
            item.setCommissionBase(gross);
            item.setSpecialRate(req.specialRate() != null ? MoneyUtils.scale6(req.specialRate()) : null);
            item.setSpecialRateApproved(Boolean.TRUE.equals(req.specialRateApproved()));
            item.setRateSnapshot(BigDecimal.ZERO);
            item.setBasisTypeSnapshot("TAX_INCLUDED");
            item.setExpectedCommission(MoneyUtils.ZERO);
            item.setNetReceivedAmount(MoneyUtils.ZERO);
            item.setCumulativeAccruedCommission(MoneyUtils.ZERO);
            item.setCreatedBy(actorId);
            itemMapper.insert(item);
            savedItems.add(item);

            totalGross = MoneyUtils.scale2(totalGross.add(gross));
            totalNet = MoneyUtils.scale2(totalNet.add(net));
        }

        order.setGrossAmount(totalGross);
        order.setNetAmount(totalNet);
        orderMapper.updateById(order);

        auditService.record("ORDER_CREATE", "sales_order", order.getId(), null,
                Map.of("orderNo", order.getOrderNo(), "grossAmount", totalGross), "创建草稿订单");
        return Map.of("order", order, "items", savedItems);
    }

    /**
     * Rejects direct edits to financial amounts once order is CONFIRMED (ORD-02).
     */
    @Transactional
    public SalesOrder updateOrderAmount(Long orderId, BigDecimal newGrossAmount) {
        SalesOrder order = orderMapper.selectByIdForUpdate(orderId);
        if (order == null) throw BizException.notFound("订单不存在");
        if (!"DRAFT".equals(order.getStatus())) {
            throw BizException.conflict("已确认订单禁止直接修改金额，请走审批更正单流程");
        }
        order.setGrossAmount(MoneyUtils.scale2(newGrossAmount));
        orderMapper.updateById(order);
        return order;
    }

    /**
     * Confirms order: locks partner_id_snapshot, assignment_id, commission_base, rate_snapshot,
     * rule_version_id, and expected_commission (ORD-01).
     */
    @Transactional
    public Map<String, Object> confirmOrder(Long orderId) {
        SalesOrder order = orderMapper.selectByIdForUpdate(orderId);
        if (order == null) throw BizException.notFound("订单不存在");
        if (!"DRAFT".equals(order.getStatus())) {
            throw BizException.conflict("仅草稿状态订单允许确认");
        }

        CustomerAssignmentCurrent assign = assignmentCurrentMapper.selectById(order.getCustomerId());
        Long partnerId = assign != null ? assign.getPartnerId() : null;
        Long assignmentId = assign != null ? assign.getAssignmentId() : null;
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        List<SalesOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<SalesOrderItem>().eq(SalesOrderItem::getOrderId, orderId).orderByAsc(SalesOrderItem::getId));

        BigDecimal totalExpected = MoneyUtils.ZERO;
        for (SalesOrderItem item : items) {
            if (partnerId == null) {
                // Company house account -> no channel commission
                item.setRateSnapshot(MoneyUtils.scale6(BigDecimal.ZERO));
                item.setCommissionBase(item.getGrossAmount());
                item.setExpectedCommission(MoneyUtils.ZERO);
                itemMapper.updateById(item);
                continue;
            }

            Product prod = productMapper.selectById(item.getProductId());
            BigDecimal rate;
            String basisType = "TAX_INCLUDED";
            Long ruleVersionId = null;

            if (item.getSpecialRate() != null && Boolean.TRUE.equals(item.getSpecialRateApproved())) {
                rate = MoneyUtils.scale6(item.getSpecialRate());
            } else {
                CommissionRuleVersion rule = ruleService
                        .findApplicableRule(partnerId, prod.getCategoryId(), prod.getId(), now)
                        .orElseThrow(() -> BizException.badRequest("未匹配到生效的佣金规则，阻止确认订单（产品: " + prod.getName() + "）"));
                rate = MoneyUtils.scale6(rule.getRate());
                basisType = rule.getBasisType();
                ruleVersionId = rule.getId();
            }

            if (rate.compareTo(BigDecimal.ZERO) == 0 && !Boolean.TRUE.equals(order.getZeroCommissionApproved())) {
                throw BizException.badRequest("零佣金订单必须经过明确授权批准");
            }

            BigDecimal base = "TAX_EXCLUDED".equals(basisType)
                    ? MoneyUtils.scale2(item.getGrossAmount().subtract(item.getTax()))
                    : MoneyUtils.scale2(item.getGrossAmount());
            BigDecimal expected = MoneyUtils.multiplyMoney(base, rate);

            item.setCommissionBase(base);
            item.setRateSnapshot(rate);
            item.setBasisTypeSnapshot(basisType);
            item.setRuleVersionId(ruleVersionId);
            item.setExpectedCommission(expected);
            itemMapper.updateById(item);

            totalExpected = MoneyUtils.scale2(totalExpected.add(expected));
        }

        order.setPartnerIdSnapshot(partnerId);
        order.setAssignmentId(assignmentId);
        order.setStatus("CONFIRMED");
        order.setConfirmedAt(now);
        order.setExpectedCommission(totalExpected);
        orderMapper.updateById(order);

        auditService.record("ORDER_CONFIRM", "sales_order", orderId,
                Map.of("status", "DRAFT"),
                Map.of("status", "CONFIRMED", "partnerIdSnapshot", String.valueOf(partnerId), "expectedCommission", totalExpected),
                "确认销售订单并锁定佣金快照");
        return Map.of("order", order, "items", items);
    }

    /**
     * Approved adjustment for confirmed orders (ORD-02).
     */
    @Transactional
    public OrderAdjustment adjustConfirmedOrder(Long orderId, Long orderItemId, String type, BigDecimal delta, String reason) {
        if (reason == null || reason.isBlank()) throw BizException.badRequest("更正单必须填写原因");
        SalesOrder order = orderMapper.selectByIdForUpdate(orderId);
        if (order == null) throw BizException.notFound("订单不存在");
        if ("DRAFT".equals(order.getStatus())) {
            throw BizException.badRequest("草稿订单无需走更正单流程");
        }
        SalesOrderItem item = itemMapper.selectById(orderItemId);
        if (item == null || !orderId.equals(item.getOrderId())) {
            throw BizException.notFound("订单行不存在");
        }

        BigDecimal newGross = MoneyUtils.scale2(item.getGrossAmount().add(delta));
        if (newGross.compareTo(item.getNetReceivedAmount()) < 0) {
            throw BizException.conflict("更正后金额不能小于已确认净回款金额，请先走退款流程");
        }
        BigDecimal newBase = MoneyUtils.scale2(item.getCommissionBase().add(delta));
        BigDecimal newExpected = MoneyUtils.multiplyMoney(newBase, item.getRateSnapshot());
        BigDecimal expectedDiff = MoneyUtils.scale2(newExpected.subtract(item.getExpectedCommission()));

        item.setGrossAmount(newGross);
        item.setCommissionBase(newBase);
        item.setExpectedCommission(newExpected);
        itemMapper.updateById(item);

        order.setGrossAmount(MoneyUtils.scale2(order.getGrossAmount().add(delta)));
        order.setExpectedCommission(MoneyUtils.scale2(order.getExpectedCommission().add(expectedDiff)));
        orderMapper.updateById(order);

        OrderAdjustment adj = new OrderAdjustment();
        adj.setOriginalOrderId(orderId);
        adj.setOrderItemId(orderItemId);
        adj.setType(type == null ? "AMOUNT_CORRECTION" : type);
        adj.setReason(reason);
        adj.setDelta(MoneyUtils.scale2(delta));
        adj.setApprovedBy(SecurityUtils.currentUserId());
        adj.setApprovedAt(LocalDateTime.now(ZoneOffset.UTC));
        adj.setCreatedBy(SecurityUtils.currentUserId());
        adjustmentMapper.insert(adj);

        auditService.record("ORDER_ADJUST", "sales_order", orderId, null,
                Map.of("adjustmentId", adj.getId(), "delta", delta, "newGross", order.getGrossAmount()), reason);
        return adj;
    }

    public List<SalesOrder> listAllOrders() {
        return orderMapper.selectList(new LambdaQueryWrapper<SalesOrder>().orderByDesc(SalesOrder::getCreatedAt));
    }

    public Map<String, Object> getOrderDetailForAdmin(Long orderId) {
        SalesOrder order = orderMapper.selectById(orderId);
        if (order == null) throw BizException.notFound("订单不存在");
        List<SalesOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<SalesOrderItem>().eq(SalesOrderItem::getOrderId, orderId));
        return Map.of("order", order, "items", items);
    }

    /**
     * Partner view: strictly own snapshot orders (status != DRAFT), strips internalRemark & cost.
     */
    public List<Map<String, Object>> listOrdersForPartner(Long partnerId) {
        List<SalesOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<SalesOrder>()
                .eq(SalesOrder::getPartnerIdSnapshot, partnerId)
                .ne(SalesOrder::getStatus, "DRAFT")
                .orderByDesc(SalesOrder::getConfirmedAt));
        List<Map<String, Object>> result = new ArrayList<>();
        for (SalesOrder o : orders) {
            result.add(toPartnerOrderDto(o));
        }
        return result;
    }

    public Map<String, Object> getOrderDetailForPartner(Long partnerId, Long orderId) {
        SalesOrder o = orderMapper.selectOne(new LambdaQueryWrapper<SalesOrder>()
                .eq(SalesOrder::getId, orderId)
                .eq(SalesOrder::getPartnerIdSnapshot, partnerId)
                .ne(SalesOrder::getStatus, "DRAFT"));
        if (o == null) {
            throw BizException.notFound("资源不存在");
        }
        List<SalesOrderItem> items = itemMapper.selectList(
                new LambdaQueryWrapper<SalesOrderItem>().eq(SalesOrderItem::getOrderId, orderId));
        Map<String, Object> dto = toPartnerOrderDto(o);
        List<Map<String, Object>> itemDtos = new ArrayList<>();
        for (SalesOrderItem it : items) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", it.getId());
            m.put("productId", it.getProductId());
            m.put("productSnapshot", it.getProductSnapshot());
            m.put("quantity", it.getQuantity());
            m.put("unitPrice", it.getUnitPrice());
            m.put("grossAmount", it.getGrossAmount());
            m.put("rateSnapshot", it.getRateSnapshot());
            m.put("expectedCommission", it.getExpectedCommission());
            m.put("netReceivedAmount", it.getNetReceivedAmount());
            m.put("cumulativeAccruedCommission", it.getCumulativeAccruedCommission());
            itemDtos.add(m);
        }
        dto.put("items", itemDtos);
        return dto;
    }

    private Map<String, Object> toPartnerOrderDto(SalesOrder o) {
        Customer c = customerMapper.selectById(o.getCustomerId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("customerId", o.getCustomerId());
        m.put("customerName", c != null ? c.getLegalName() : "");
        m.put("projectName", o.getProjectName());
        m.put("status", o.getStatus());
        m.put("deliveryStatus", o.getDeliveryStatus());
        m.put("receiptStatus", o.getReceiptStatus());
        m.put("confirmedAt", o.getConfirmedAt());
        m.put("grossAmount", o.getGrossAmount());
        m.put("receivedAmount", o.getReceivedAmount());
        m.put("expectedCommission", o.getExpectedCommission());
        return m;
    }

    private String toProductSnapshotJson(Product p) {
        try {
            // Snapshot intentionally excludes internalCost
            return objectMapper.writeValueAsString(Map.of(
                    "sku", p.getSku(),
                    "name", p.getName(),
                    "spec", p.getSpec() == null ? "" : p.getSpec(),
                    "unit", p.getUnit(),
                    "categoryId", p.getCategoryId()
            ));
        } catch (Exception e) {
            return "{}";
        }
    }
}
