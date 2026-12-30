package com.glowdesk.modules.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.NoGenerator;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.inventory.dto.CategorySaveRequest;
import com.glowdesk.modules.inventory.dto.ProductSaveRequest;
import com.glowdesk.modules.inventory.dto.PurchaseSaveRequest;
import com.glowdesk.modules.inventory.dto.StockAdjustRequest;
import com.glowdesk.modules.inventory.dto.SupplierSaveRequest;
import com.glowdesk.modules.inventory.entity.InvCategory;
import com.glowdesk.modules.inventory.entity.InvProduct;
import com.glowdesk.modules.inventory.entity.InvPurchase;
import com.glowdesk.modules.inventory.entity.InvPurchaseItem;
import com.glowdesk.modules.inventory.entity.InvStock;
import com.glowdesk.modules.inventory.entity.InvStockRecord;
import com.glowdesk.modules.inventory.entity.InvSupplier;
import com.glowdesk.modules.inventory.mapper.InvCategoryMapper;
import com.glowdesk.modules.inventory.mapper.InvProductMapper;
import com.glowdesk.modules.inventory.mapper.InvPurchaseItemMapper;
import com.glowdesk.modules.inventory.mapper.InvPurchaseMapper;
import com.glowdesk.modules.inventory.mapper.InvStockMapper;
import com.glowdesk.modules.inventory.mapper.InvStockRecordMapper;
import com.glowdesk.modules.inventory.mapper.InvSupplierMapper;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InvCategoryMapper categoryMapper;
    private final InvSupplierMapper supplierMapper;
    private final InvProductMapper productMapper;
    private final InvStockMapper stockMapper;
    private final InvPurchaseMapper purchaseMapper;
    private final InvPurchaseItemMapper purchaseItemMapper;
    private final InvStockRecordMapper stockRecordMapper;

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal scale(BigDecimal v) {
        return nz(v).setScale(2, RoundingMode.HALF_UP);
    }

    private Long resolveStore(Long storeId) {
        Long s = storeId != null ? storeId : TenantContext.getStoreId();
        if (s == null) {
            throw new BizException(400, "请选择门店");
        }
        return s;
    }

    // ---------- 分类 ----------

    public List<InvCategory> categoryList() {
        return categoryMapper.selectList(new LambdaQueryWrapper<InvCategory>()
                .orderByAsc(InvCategory::getSortOrder).orderByAsc(InvCategory::getId));
    }

    @Transactional(rollbackFor = Exception.class)
    public InvCategory saveCategory(Long id, CategorySaveRequest req) {
        InvCategory c = id == null ? new InvCategory() : categoryMapper.selectById(id);
        if (c == null) {
            throw new BizException(404, "商品分类不存在");
        }
        c.setName(req.getName().trim());
        c.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        c.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        if (id == null) {
            c.setTenantId(TenantContext.getTenantId());
            categoryMapper.insert(c);
        } else {
            categoryMapper.updateById(c);
        }
        return c;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        InvCategory c = categoryMapper.selectById(id);
        if (c == null) {
            throw new BizException(404, "商品分类不存在");
        }
        Long cnt = productMapper.selectCount(new LambdaQueryWrapper<InvProduct>().eq(InvProduct::getCategoryId, id));
        if (cnt != null && cnt > 0) {
            throw new BizException(400, "该分类下仍有商品，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    // ---------- 供应商 ----------

    public PageResult<InvSupplier> supplierPage(String keyword, long page, long size) {
        LambdaQueryWrapper<InvSupplier> qw = new LambdaQueryWrapper<InvSupplier>()
                .like(StringUtils.hasText(keyword), InvSupplier::getName, keyword)
                .orderByDesc(InvSupplier::getId);
        Page<InvSupplier> p = supplierMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    public List<InvSupplier> supplierOptions() {
        return supplierMapper.selectList(new LambdaQueryWrapper<InvSupplier>().eq(InvSupplier::getStatus, 1).orderByAsc(InvSupplier::getId));
    }

    @Transactional(rollbackFor = Exception.class)
    public InvSupplier saveSupplier(Long id, SupplierSaveRequest req) {
        InvSupplier s = id == null ? new InvSupplier() : supplierMapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "供应商不存在");
        }
        s.setName(req.getName().trim());
        s.setContactName(req.getContactName());
        s.setPhone(req.getPhone());
        s.setAddress(req.getAddress());
        s.setRemark(req.getRemark());
        s.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        if (id == null) {
            s.setTenantId(TenantContext.getTenantId());
            supplierMapper.insert(s);
        } else {
            supplierMapper.updateById(s);
        }
        return s;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteSupplier(Long id) {
        InvSupplier s = supplierMapper.selectById(id);
        if (s == null) {
            throw new BizException(404, "供应商不存在");
        }
        supplierMapper.deleteById(id);
    }

    // ---------- 商品 ----------

    public PageResult<Map<String, Object>> productPage(String keyword, Long categoryId, Integer status, Long storeId, long page, long size) {
        Long store = resolveStore(storeId);
        LambdaQueryWrapper<InvProduct> qw = new LambdaQueryWrapper<InvProduct>()
                .and(StringUtils.hasText(keyword), w -> w.like(InvProduct::getName, keyword).or().like(InvProduct::getSkuCode, keyword))
                .eq(categoryId != null, InvProduct::getCategoryId, categoryId)
                .eq(status != null, InvProduct::getStatus, status)
                .orderByDesc(InvProduct::getId);
        Page<InvProduct> p = productMapper.selectPage(new Page<>(page, size), qw);
        List<Long> ids = p.getRecords().stream().map(InvProduct::getId).toList();
        Map<Long, InvStock> stockMap = new HashMap<>();
        Map<Long, InvCategory> catMap = categoryMapper.selectList(null).stream().collect(Collectors.toMap(InvCategory::getId, c -> c));
        if (!ids.isEmpty()) {
            stockMap = stockMapper.selectList(new LambdaQueryWrapper<InvStock>()
                            .eq(InvStock::getStoreId, store).in(InvStock::getProductId, ids))
                    .stream().collect(Collectors.toMap(InvStock::getProductId, s -> s));
        }
        List<Map<String, Object>> records = new ArrayList<>();
        for (InvProduct prod : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", prod.getId());
            m.put("categoryId", prod.getCategoryId());
            InvCategory cat = catMap.get(prod.getCategoryId());
            m.put("categoryName", cat == null ? null : cat.getName());
            m.put("name", prod.getName());
            m.put("skuCode", prod.getSkuCode());
            m.put("unit", prod.getUnit());
            m.put("spec", prod.getSpec());
            m.put("costPrice", prod.getCostPrice());
            m.put("retailPrice", prod.getRetailPrice());
            m.put("memberPrice", prod.getMemberPrice());
            m.put("imageUrl", prod.getImageUrl());
            m.put("description", prod.getDescription());
            m.put("status", prod.getStatus());
            InvStock stock = stockMap.get(prod.getId());
            m.put("stockQty", stock == null ? 0 : stock.getQuantity());
            m.put("safetyStock", stock == null ? 0 : stock.getSafetyStock());
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    public List<Map<String, Object>> productOptions(String keyword, Long storeId) {
        Long store = resolveStore(storeId);
        List<InvProduct> products = productMapper.selectList(new LambdaQueryWrapper<InvProduct>()
                .eq(InvProduct::getStatus, 1)
                .and(StringUtils.hasText(keyword), w -> w.like(InvProduct::getName, keyword).or().like(InvProduct::getSkuCode, keyword))
                .orderByAsc(InvProduct::getId));
        Map<Long, InvStock> stockMap = new HashMap<>();
        if (!products.isEmpty()) {
            stockMap = stockMapper.selectList(new LambdaQueryWrapper<InvStock>()
                            .eq(InvStock::getStoreId, store)
                            .in(InvStock::getProductId, products.stream().map(InvProduct::getId).toList()))
                    .stream().collect(Collectors.toMap(InvStock::getProductId, s -> s));
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (InvProduct prod : products) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", prod.getId());
            m.put("name", prod.getName());
            m.put("skuCode", prod.getSkuCode());
            m.put("unit", prod.getUnit());
            m.put("spec", prod.getSpec());
            m.put("costPrice", prod.getCostPrice());
            m.put("retailPrice", prod.getRetailPrice());
            m.put("memberPrice", prod.getMemberPrice());
            m.put("stockQty", stockMap.containsKey(prod.getId()) ? stockMap.get(prod.getId()).getQuantity() : 0);
            list.add(m);
        }
        return list;
    }

    @Transactional(rollbackFor = Exception.class)
    public InvProduct saveProduct(Long id, ProductSaveRequest req) {
        if (req.getCategoryId() != null && categoryMapper.selectById(req.getCategoryId()) == null) {
            throw new BizException(404, "商品分类不存在");
        }
        InvProduct existing = productMapper.selectOne(new LambdaQueryWrapper<InvProduct>()
                .eq(InvProduct::getSkuCode, req.getSkuCode().trim())
                .ne(id != null, InvProduct::getId, id)
                .last("LIMIT 1"));
        if (existing != null) {
            throw new BizException(400, "商品编码已存在");
        }
        InvProduct prod = id == null ? new InvProduct() : productMapper.selectById(id);
        if (prod == null) {
            throw new BizException(404, "商品不存在");
        }
        prod.setCategoryId(req.getCategoryId());
        prod.setName(req.getName().trim());
        prod.setSkuCode(req.getSkuCode().trim());
        prod.setUnit(StringUtils.hasText(req.getUnit()) ? req.getUnit() : "件");
        prod.setSpec(req.getSpec());
        prod.setCostPrice(scale(req.getCostPrice()));
        prod.setRetailPrice(scale(req.getRetailPrice()));
        prod.setMemberPrice(scale(req.getMemberPrice()));
        prod.setImageUrl(req.getImageUrl());
        prod.setDescription(req.getDescription());
        prod.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        if (id == null) {
            prod.setTenantId(TenantContext.getTenantId());
            productMapper.insert(prod);
        } else {
            productMapper.updateById(prod);
        }
        return prod;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteProduct(Long id) {
        InvProduct prod = productMapper.selectById(id);
        if (prod == null) {
            throw new BizException(404, "商品不存在");
        }
        productMapper.deleteById(id);
    }

    // ---------- 库存 ----------

    public PageResult<Map<String, Object>> stockPage(Long storeId, String keyword, Boolean lowStock, long page, long size) {
        Long store = resolveStore(storeId);
        Page<InvStock> p = stockMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getStoreId, store)
                .orderByDesc(InvStock::getId));
        List<Long> productIds = p.getRecords().stream().map(InvStock::getProductId).toList();
        Map<Long, InvProduct> productMap = productIds.isEmpty() ? Map.of()
                : productMapper.selectBatchIds(productIds).stream().collect(Collectors.toMap(InvProduct::getId, x -> x));
        List<Map<String, Object>> records = new ArrayList<>();
        for (InvStock s : p.getRecords()) {
            InvProduct prod = productMap.get(s.getProductId());
            if (StringUtils.hasText(keyword)) {
                boolean match = prod != null && (prod.getName().contains(keyword)
                        || (prod.getSkuCode() != null && prod.getSkuCode().contains(keyword)));
                if (!match) {
                    continue;
                }
            }
            if (Boolean.TRUE.equals(lowStock) && s.getQuantity() > s.getSafetyStock()) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("storeId", s.getStoreId());
            m.put("productId", s.getProductId());
            m.put("productName", prod == null ? null : prod.getName());
            m.put("skuCode", prod == null ? null : prod.getSkuCode());
            m.put("unit", prod == null ? null : prod.getUnit());
            m.put("spec", prod == null ? null : prod.getSpec());
            m.put("costPrice", prod == null ? null : prod.getCostPrice());
            m.put("retailPrice", prod == null ? null : prod.getRetailPrice());
            m.put("quantity", s.getQuantity());
            m.put("safetyStock", s.getSafetyStock());
            m.put("updatedAt", s.getUpdatedAt());
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    public PageResult<InvStockRecord> stockRecords(Long storeId, Long productId, String recordType, long page, long size) {
        LambdaQueryWrapper<InvStockRecord> qw = new LambdaQueryWrapper<InvStockRecord>()
                .eq(storeId != null, InvStockRecord::getStoreId, storeId)
                .eq(productId != null, InvStockRecord::getProductId, productId)
                .eq(StringUtils.hasText(recordType), InvStockRecord::getRecordType, recordType)
                .orderByDesc(InvStockRecord::getId);
        Page<InvStockRecord> p = stockRecordMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    private InvStock getOrCreateStock(Long storeId, Long productId, boolean create) {
        InvStock stock = stockMapper.selectForUpdate(TenantContext.getTenantId(), storeId, productId);
        if (stock == null) {
            if (!create) {
                return null;
            }
            stock = new InvStock();
            stock.setTenantId(TenantContext.getTenantId());
            stock.setStoreId(storeId);
            stock.setProductId(productId);
            stock.setQuantity(0);
            stock.setSafetyStock(5);
            stock.setUpdatedAt(TimeUtils.now());
            stockMapper.insert(stock);
            stock = stockMapper.selectForUpdate(TenantContext.getTenantId(), storeId, productId);
        }
        return stock;
    }

    private void writeRecord(Long storeId, Long productId, String type, int change, int before, int after,
                             Long bizId, String bizNo, String remark) {
        InvStockRecord rec = new InvStockRecord();
        rec.setTenantId(TenantContext.getTenantId());
        rec.setStoreId(storeId);
        rec.setProductId(productId);
        rec.setRecordType(type);
        rec.setQuantityChange(change);
        rec.setBeforeQty(before);
        rec.setAfterQty(after);
        rec.setBizId(bizId);
        rec.setBizNo(bizNo);
        rec.setRemark(remark);
        rec.setOperatorId(TenantContext.getUserId());
        rec.setCreatedAt(TimeUtils.now());
        stockRecordMapper.insert(rec);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> adjustStock(StockAdjustRequest req) {
        Long store = resolveStore(req.getStoreId());
        int delta = req.getQuantityChange() == null ? 0 : req.getQuantityChange();
        if (delta == 0) {
            throw new BizException(400, "调整数量不能为 0");
        }
        InvProduct prod = productMapper.selectById(req.getProductId());
        if (prod == null) {
            throw new BizException(404, "商品不存在");
        }
        InvStock stock = getOrCreateStock(store, prod.getId(), true);
        int before = stock.getQuantity() == null ? 0 : stock.getQuantity();
        int after = before + delta;
        if (after < 0) {
            throw new BizException(400, "调整后库存不能为负，当前库存 " + before);
        }
        stock.setQuantity(after);
        stock.setUpdatedAt(TimeUtils.now());
        stockMapper.updateById(stock);
        writeRecord(store, prod.getId(), "ADJUST", delta, before, after, null, null, req.getRemark());
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("stock", stock);
        resp.put("beforeQty", before);
        resp.put("afterQty", after);
        return resp;
    }

    // ---------- 采购入库 ----------

    public PageResult<Map<String, Object>> purchasePage(Long storeId, String status, long page, long size) {
        LambdaQueryWrapper<InvPurchase> qw = new LambdaQueryWrapper<InvPurchase>()
                .eq(storeId != null, InvPurchase::getStoreId, storeId)
                .eq(StringUtils.hasText(status), InvPurchase::getStatus, status)
                .orderByDesc(InvPurchase::getId);
        Page<InvPurchase> p = purchaseMapper.selectPage(new Page<>(page, size), qw);
        Map<Long, InvSupplier> supMap = supplierMapper.selectList(null).stream().collect(Collectors.toMap(InvSupplier::getId, s -> s));
        Map<Long, List<InvPurchaseItem>> itemMap = new HashMap<>();
        if (!p.getRecords().isEmpty()) {
            itemMap = purchaseItemMapper.selectList(new LambdaQueryWrapper<InvPurchaseItem>()
                            .in(InvPurchaseItem::getPurchaseId, p.getRecords().stream().map(InvPurchase::getId).toList()))
                    .stream().collect(Collectors.groupingBy(InvPurchaseItem::getPurchaseId));
        }
        List<Map<String, Object>> records = new ArrayList<>();
        for (InvPurchase pur : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", pur.getId());
            m.put("storeId", pur.getStoreId());
            m.put("purchaseNo", pur.getPurchaseNo());
            m.put("supplierId", pur.getSupplierId());
            InvSupplier sup = supMap.get(pur.getSupplierId());
            m.put("supplierName", sup == null ? null : sup.getName());
            m.put("totalAmount", pur.getTotalAmount());
            m.put("status", pur.getStatus());
            m.put("remark", pur.getRemark());
            m.put("confirmedAt", pur.getConfirmedAt());
            m.put("createdAt", pur.getCreatedAt());
            m.put("items", itemMap.getOrDefault(pur.getId(), List.of()));
            records.add(m);
        }
        return new PageResult<>(records, p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createPurchase(PurchaseSaveRequest req) {
        Long store = resolveStore(req.getStoreId());
        if (req.getSupplierId() != null && supplierMapper.selectById(req.getSupplierId()) == null) {
            throw new BizException(404, "供应商不存在");
        }
        InvPurchase pur = new InvPurchase();
        pur.setTenantId(TenantContext.getTenantId());
        pur.setStoreId(store);
        pur.setPurchaseNo(NoGenerator.next("PO"));
        pur.setSupplierId(req.getSupplierId());
        pur.setStatus("DRAFT");
        pur.setOperatorId(TenantContext.getUserId());
        pur.setRemark(req.getRemark());
        BigDecimal total = BigDecimal.ZERO;
        List<InvPurchaseItem> items = new ArrayList<>();
        for (PurchaseSaveRequest.Item it : req.getItems()) {
            InvProduct prod = productMapper.selectById(it.getProductId());
            if (prod == null) {
                throw new BizException(404, "商品不存在：" + it.getProductId());
            }
            InvPurchaseItem pi = new InvPurchaseItem();
            pi.setTenantId(TenantContext.getTenantId());
            pi.setProductId(prod.getId());
            pi.setProductName(prod.getName());
            pi.setQuantity(it.getQuantity());
            pi.setCostPrice(scale(it.getCostPrice()));
            pi.setAmount(scale(it.getCostPrice().multiply(BigDecimal.valueOf(it.getQuantity()))));
            total = total.add(pi.getAmount());
            items.add(pi);
        }
        pur.setTotalAmount(scale(total));
        purchaseMapper.insert(pur);
        for (InvPurchaseItem pi : items) {
            pi.setPurchaseId(pur.getId());
            purchaseItemMapper.insert(pi);
        }
        return Map.of("purchase", pur, "items", items);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> confirmPurchase(Long id) {
        InvPurchase pur = purchaseMapper.selectById(id);
        if (pur == null) {
            throw new BizException(404, "采购单不存在");
        }
        if (!"DRAFT".equals(pur.getStatus())) {
            throw new BizException(400, "采购单状态不允许入库：" + pur.getStatus());
        }
        List<InvPurchaseItem> items = purchaseItemMapper.selectList(new LambdaQueryWrapper<InvPurchaseItem>()
                .eq(InvPurchaseItem::getPurchaseId, id));
        if (items.isEmpty()) {
            throw new BizException(400, "采购单没有商品明细");
        }
        for (InvPurchaseItem it : items) {
            InvStock stock = getOrCreateStock(pur.getStoreId(), it.getProductId(), true);
            int before = stock.getQuantity() == null ? 0 : stock.getQuantity();
            int after = before + it.getQuantity();
            stock.setQuantity(after);
            stock.setUpdatedAt(TimeUtils.now());
            stockMapper.updateById(stock);
            writeRecord(pur.getStoreId(), it.getProductId(), "PURCHASE_IN", it.getQuantity(), before, after,
                    pur.getId(), pur.getPurchaseNo(), "采购入库");
        }
        pur.setStatus("CONFIRMED");
        pur.setConfirmedAt(TimeUtils.now());
        purchaseMapper.updateById(pur);
        return Map.of("purchase", pur, "items", items);
    }

    // ---------- 收银扣减 / 退款回退（由订单服务调用） ----------

    @Transactional(rollbackFor = Exception.class)
    public void consume(Long storeId, Long productId, int quantity, Long orderId, String orderNo, String remark) {
        if (quantity <= 0) {
            return;
        }
        InvProduct prod = productMapper.selectById(productId);
        if (prod == null) {
            throw new BizException(404, "商品不存在：" + productId);
        }
        InvStock stock = getOrCreateStock(storeId, productId, false);
        if (stock == null || (stock.getQuantity() == null ? 0 : stock.getQuantity()) < quantity) {
            int cur = stock == null || stock.getQuantity() == null ? 0 : stock.getQuantity();
            throw new BizException(400, "商品【" + prod.getName() + "】库存不足，当前库存 " + cur);
        }
        int before = stock.getQuantity();
        int after = before - quantity;
        stock.setQuantity(after);
        stock.setUpdatedAt(TimeUtils.now());
        stockMapper.updateById(stock);
        writeRecord(storeId, productId, "CONSUME", -quantity, before, after, orderId, orderNo,
                remark == null ? "订单消费出库" : remark);
    }

    @Transactional(rollbackFor = Exception.class)
    public void returnGoods(Long storeId, Long productId, int quantity, Long orderId, String orderNo, String remark) {
        if (quantity <= 0) {
            return;
        }
        InvStock stock = getOrCreateStock(storeId, productId, true);
        int before = stock.getQuantity() == null ? 0 : stock.getQuantity();
        int after = before + quantity;
        stock.setQuantity(after);
        stock.setUpdatedAt(TimeUtils.now());
        stockMapper.updateById(stock);
        writeRecord(storeId, productId, "REFUND_RETURN", quantity, before, after, orderId, orderNo,
                remark == null ? "订单退款退回库存" : remark);
    }

    public InvProduct requireProduct(Long productId) {
        InvProduct prod = productId == null ? null : productMapper.selectById(productId);
        if (prod == null) {
            throw new BizException(404, "商品不存在：" + productId);
        }
        return prod;
    }
}
