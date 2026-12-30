package com.glowdesk.modules.inventory.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.inventory.dto.CategorySaveRequest;
import com.glowdesk.modules.inventory.dto.ProductSaveRequest;
import com.glowdesk.modules.inventory.dto.PurchaseSaveRequest;
import com.glowdesk.modules.inventory.dto.StockAdjustRequest;
import com.glowdesk.modules.inventory.dto.SupplierSaveRequest;
import com.glowdesk.modules.inventory.entity.InvCategory;
import com.glowdesk.modules.inventory.entity.InvProduct;
import com.glowdesk.modules.inventory.entity.InvStockRecord;
import com.glowdesk.modules.inventory.entity.InvSupplier;
import com.glowdesk.modules.inventory.service.InventoryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "库存管理")
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('inventory:list')")
    public ApiResponse<List<InvCategory>> categories() {
        return ApiResponse.ok(inventoryService.categoryList());
    }

    @PostMapping("/categories")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "新增商品分类")
    public ApiResponse<InvCategory> createCategory(@Valid @RequestBody CategorySaveRequest request) {
        return ApiResponse.ok(inventoryService.saveCategory(null, request));
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "修改商品分类")
    public ApiResponse<InvCategory> updateCategory(@PathVariable Long id, @Valid @RequestBody CategorySaveRequest request) {
        return ApiResponse.ok(inventoryService.saveCategory(id, request));
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "删除商品分类")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        inventoryService.deleteCategory(id);
        return ApiResponse.ok();
    }

    @GetMapping("/suppliers")
    @PreAuthorize("hasAuthority('inventory:list')")
    public ApiResponse<PageResult<InvSupplier>> suppliers(@RequestParam(required = false) String keyword,
                                                          @RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(inventoryService.supplierPage(keyword, page, size));
    }

    @GetMapping("/suppliers/options")
    @PreAuthorize("hasAuthority('inventory:list')")
    public ApiResponse<List<InvSupplier>> supplierOptions() {
        return ApiResponse.ok(inventoryService.supplierOptions());
    }

    @PostMapping("/suppliers")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "新增供应商")
    public ApiResponse<InvSupplier> createSupplier(@Valid @RequestBody SupplierSaveRequest request) {
        return ApiResponse.ok(inventoryService.saveSupplier(null, request));
    }

    @PutMapping("/suppliers/{id}")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "修改供应商")
    public ApiResponse<InvSupplier> updateSupplier(@PathVariable Long id, @Valid @RequestBody SupplierSaveRequest request) {
        return ApiResponse.ok(inventoryService.saveSupplier(id, request));
    }

    @DeleteMapping("/suppliers/{id}")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "删除供应商")
    public ApiResponse<Void> deleteSupplier(@PathVariable Long id) {
        inventoryService.deleteSupplier(id);
        return ApiResponse.ok();
    }

    @GetMapping("/products")
    @PreAuthorize("hasAuthority('inventory:list')")
    public ApiResponse<PageResult<Map<String, Object>>> products(@RequestParam(required = false) String keyword,
                                                                 @RequestParam(required = false) Long categoryId,
                                                                 @RequestParam(required = false) Integer status,
                                                                 @RequestParam(required = false) Long storeId,
                                                                 @RequestParam(defaultValue = "1") long page,
                                                                 @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(inventoryService.productPage(keyword, categoryId, status, storeId, page, size));
    }

    @GetMapping("/products/options")
    @PreAuthorize("hasAuthority('inventory:list')")
    public ApiResponse<List<Map<String, Object>>> productOptions(@RequestParam(required = false) String keyword,
                                                                 @RequestParam(required = false) Long storeId) {
        return ApiResponse.ok(inventoryService.productOptions(keyword, storeId));
    }

    @PostMapping("/products")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "新增商品")
    public ApiResponse<InvProduct> createProduct(@Valid @RequestBody ProductSaveRequest request) {
        return ApiResponse.ok(inventoryService.saveProduct(null, request));
    }

    @PutMapping("/products/{id}")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "修改商品")
    public ApiResponse<InvProduct> updateProduct(@PathVariable Long id, @Valid @RequestBody ProductSaveRequest request) {
        return ApiResponse.ok(inventoryService.saveProduct(id, request));
    }

    @DeleteMapping("/products/{id}")
    @PreAuthorize("hasAuthority('inventory:edit')")
    @OperLog(module = "库存管理", operation = "删除商品")
    public ApiResponse<Void> deleteProduct(@PathVariable Long id) {
        inventoryService.deleteProduct(id);
        return ApiResponse.ok();
    }

    @GetMapping("/stocks")
    @PreAuthorize("hasAuthority('inventory:list')")
    public ApiResponse<PageResult<Map<String, Object>>> stocks(@RequestParam(required = false) Long storeId,
                                                               @RequestParam(required = false) String keyword,
                                                               @RequestParam(required = false) Boolean lowStock,
                                                               @RequestParam(defaultValue = "1") long page,
                                                               @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(inventoryService.stockPage(storeId, keyword, lowStock, page, size));
    }

    @PostMapping("/stocks/adjust")
    @PreAuthorize("hasAuthority('inventory:adjust')")
    @OperLog(module = "库存管理", operation = "库存调整")
    public ApiResponse<Map<String, Object>> adjust(@Valid @RequestBody StockAdjustRequest request) {
        return ApiResponse.ok(inventoryService.adjustStock(request));
    }

    @GetMapping("/stock-records")
    @PreAuthorize("hasAuthority('inventory:list')")
    public ApiResponse<PageResult<InvStockRecord>> stockRecords(@RequestParam(required = false) Long storeId,
                                                                @RequestParam(required = false) Long productId,
                                                                @RequestParam(required = false) String recordType,
                                                                @RequestParam(defaultValue = "1") long page,
                                                                @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(inventoryService.stockRecords(storeId, productId, recordType, page, size));
    }

    @GetMapping("/purchases")
    @PreAuthorize("hasAuthority('inventory:list')")
    public ApiResponse<PageResult<Map<String, Object>>> purchases(@RequestParam(required = false) Long storeId,
                                                                  @RequestParam(required = false) String status,
                                                                  @RequestParam(defaultValue = "1") long page,
                                                                  @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(inventoryService.purchasePage(storeId, status, page, size));
    }

    @PostMapping("/purchases")
    @PreAuthorize("hasAuthority('inventory:purchase')")
    @OperLog(module = "库存管理", operation = "新建采购单")
    public ApiResponse<Map<String, Object>> createPurchase(@Valid @RequestBody PurchaseSaveRequest request) {
        return ApiResponse.ok(inventoryService.createPurchase(request));
    }

    @PostMapping("/purchases/{id}/confirm")
    @PreAuthorize("hasAuthority('inventory:purchase')")
    @OperLog(module = "库存管理", operation = "采购入库确认")
    public ApiResponse<Map<String, Object>> confirmPurchase(@PathVariable Long id) {
        return ApiResponse.ok(inventoryService.confirmPurchase(id));
    }
}
