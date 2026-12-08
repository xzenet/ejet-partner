package com.ejet.partner.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ejet.partner.common.BizException;
import com.ejet.partner.product.entity.Product;
import com.ejet.partner.product.entity.ProductAsset;
import com.ejet.partner.product.entity.ProductCategory;
import com.ejet.partner.product.mapper.ProductAssetMapper;
import com.ejet.partner.product.mapper.ProductCategoryMapper;
import com.ejet.partner.product.mapper.ProductMapper;
import com.ejet.partner.sales.entity.CommissionRuleVersion;
import com.ejet.partner.sales.service.CommissionRuleService;
import com.ejet.partner.security.SecurityUtils;
import com.ejet.partner.system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductCategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final ProductAssetMapper assetMapper;
    private final CommissionRuleService ruleService;
    private final AuditService auditService;

    public List<ProductCategory> listCategories() {
        return categoryMapper.selectList(new LambdaQueryWrapper<ProductCategory>()
                .eq(ProductCategory::getStatus, "ACTIVE")
                .orderByAsc(ProductCategory::getSortOrder)
                .orderByAsc(ProductCategory::getId));
    }

    @Transactional
    public ProductCategory createCategory(String name, Integer sortOrder) {
        if (name == null || name.isBlank()) {
            throw BizException.badRequest("产品类别名称不能为空");
        }
        Long dup = categoryMapper.selectCount(new LambdaQueryWrapper<ProductCategory>()
                .eq(ProductCategory::getName, name.trim())
                .eq(ProductCategory::getStatus, "ACTIVE"));
        if (dup != null && dup > 0) {
            throw BizException.conflict("该产品类别名称已存在");
        }
        ProductCategory c = new ProductCategory();
        c.setName(name.trim());
        c.setSortOrder(sortOrder != null ? sortOrder : 99);
        c.setStatus("ACTIVE");
        c.setCreatedBy(SecurityUtils.currentUserId());
        categoryMapper.insert(c);
        auditService.record("CATEGORY_CREATE", "product_category", c.getId(), null,
                Map.of("name", c.getName(), "sortOrder", c.getSortOrder()), "新增自定义产品类别");
        return c;
    }

    @Transactional
    public ProductCategory updateCategory(Long id, String name, Integer sortOrder, String status) {
        ProductCategory c = categoryMapper.selectById(id);
        if (c == null) throw BizException.notFound("产品类别不存在");
        if (name != null && !name.isBlank()) c.setName(name.trim());
        if (sortOrder != null) c.setSortOrder(sortOrder);
        if (status != null && !status.isBlank()) c.setStatus(status.trim());
        categoryMapper.updateById(c);
        auditService.record("CATEGORY_UPDATE", "product_category", id, null,
                Map.of("name", c.getName(), "status", c.getStatus()), "编辑产品类别");
        return c;
    }

    @Transactional
    public Product createProduct(Product p) {
        if (p.getExternalPrice() == null || p.getExternalPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw BizException.badRequest("对外价格必须大于等于 0");
        }
        p.setCreatedBy(SecurityUtils.currentUserId());
        if (p.getStatus() == null) p.setStatus("PUBLISHED");
        productMapper.insert(p);
        auditService.record("PRODUCT_CREATE", "product", p.getId(), null,
                Map.of("sku", p.getSku(), "name", p.getName(), "externalPrice", p.getExternalPrice()), "创建产品");
        return p;
    }

    @Transactional
    public Product updateProduct(Long id, Product req) {
        Product existing = productMapper.selectById(id);
        if (existing == null) throw BizException.notFound("产品不存在");
        existing.setName(req.getName() != null ? req.getName() : existing.getName());
        existing.setCategoryId(req.getCategoryId() != null ? req.getCategoryId() : existing.getCategoryId());
        existing.setSpec(req.getSpec() != null ? req.getSpec() : existing.getSpec());
        existing.setUnit(req.getUnit() != null ? req.getUnit() : existing.getUnit());
        existing.setExternalPrice(req.getExternalPrice() != null ? req.getExternalPrice() : existing.getExternalPrice());
        if (req.getInternalCost() != null && SecurityUtils.hasPermission("product:cost:view")) {
            existing.setInternalCost(req.getInternalCost());
        }
        existing.setDescription(req.getDescription() != null ? req.getDescription() : existing.getDescription());
        existing.setDemoUrl(req.getDemoUrl() != null ? req.getDemoUrl() : existing.getDemoUrl());
        existing.setTags(req.getTags() != null ? req.getTags() : existing.getTags());
        existing.setStatus(req.getStatus() != null ? req.getStatus() : existing.getStatus());
        productMapper.updateById(existing);
        auditService.record("PRODUCT_UPDATE", "product", id, null, Map.of("name", existing.getName()), "更新产品");
        return existing;
    }

    @Transactional
    public ProductAsset addAsset(ProductAsset asset) {
        if (asset.getAssetUrl() != null && !asset.getAssetUrl().isBlank()) {
            String lower = asset.getAssetUrl().trim().toLowerCase();
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
                throw BizException.badRequest("外部链接仅允许 http/https 协议");
            }
        }
        asset.setStatus("ACTIVE");
        asset.setCreatedBy(SecurityUtils.currentUserId());
        assetMapper.insert(asset);
        return asset;
    }

    /**
     * Admin view: includes internalCost ONLY when caller holds product:cost:view permission.
     */
    public List<Map<String, Object>> listForAdmin(Long categoryId, String keyword) {
        boolean canSeeCost = SecurityUtils.hasPermission("product:cost:view");
        LambdaQueryWrapper<Product> qw = new LambdaQueryWrapper<Product>().orderByDesc(Product::getId);
        if (categoryId != null) qw.eq(Product::getCategoryId, categoryId);
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(Product::getName, keyword.trim()).or().like(Product::getSku, keyword.trim()));
        }
        List<Product> products = productMapper.selectList(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Product p : products) {
            Map<String, Object> m = toBaseMap(p);
            if (canSeeCost) {
                m.put("internalCost", p.getInternalCost());
            }
            m.put("assets", assetMapper.selectList(new LambdaQueryWrapper<ProductAsset>()
                    .eq(ProductAsset::getProductId, p.getId()).eq(ProductAsset::getStatus, "ACTIVE")));
            result.add(m);
        }
        return result;
    }

    /**
     * Partner view: strictly PUBLISHED products, NEVER contains internalCost, attaches partner's applicable rate.
     */
    public List<Map<String, Object>> listForPartner(Long partnerId, Long categoryId, String keyword) {
        LambdaQueryWrapper<Product> qw = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, "PUBLISHED")
                .orderByDesc(Product::getId);
        if (categoryId != null) qw.eq(Product::getCategoryId, categoryId);
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(Product::getName, keyword.trim()).or().like(Product::getTags, keyword.trim()));
        }
        List<Product> products = productMapper.selectList(qw);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Product p : products) {
            Map<String, Object> m = toBaseMap(p);
            Optional<CommissionRuleVersion> rule = ruleService.findApplicableRule(partnerId, p.getCategoryId(), p.getId(), now);
            m.put("applicableRate", rule.map(CommissionRuleVersion::getRate).orElse(null));
            m.put("basisType", rule.map(CommissionRuleVersion::getBasisType).orElse(null));
            m.put("assets", assetMapper.selectList(new LambdaQueryWrapper<ProductAsset>()
                    .eq(ProductAsset::getProductId, p.getId())
                    .eq(ProductAsset::getStatus, "ACTIVE")
                    .eq(ProductAsset::getVisibility, "PARTNER")));
            result.add(m);
        }
        return result;
    }

    public Map<String, Object> getForPartner(Long partnerId, Long productId) {
        Product p = productMapper.selectById(productId);
        if (p == null || !"PUBLISHED".equals(p.getStatus())) {
            throw BizException.notFound("资源不存在");
        }
        Map<String, Object> m = toBaseMap(p);
        Optional<CommissionRuleVersion> rule = ruleService.findApplicableRule(partnerId, p.getCategoryId(), p.getId(), LocalDateTime.now(ZoneOffset.UTC));
        m.put("applicableRate", rule.map(CommissionRuleVersion::getRate).orElse(null));
        m.put("basisType", rule.map(CommissionRuleVersion::getBasisType).orElse(null));
        m.put("assets", assetMapper.selectList(new LambdaQueryWrapper<ProductAsset>()
                .eq(ProductAsset::getProductId, p.getId())
                .eq(ProductAsset::getStatus, "ACTIVE")
                .eq(ProductAsset::getVisibility, "PARTNER")));
        return m;
    }

    private Map<String, Object> toBaseMap(Product p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("sku", p.getSku());
        m.put("categoryId", p.getCategoryId());
        m.put("name", p.getName());
        m.put("spec", p.getSpec());
        m.put("unit", p.getUnit());
        m.put("externalPrice", p.getExternalPrice());
        m.put("description", p.getDescription());
        m.put("demoUrl", p.getDemoUrl());
        m.put("tags", p.getTags());
        m.put("status", p.getStatus());
        return m;
    }
}
