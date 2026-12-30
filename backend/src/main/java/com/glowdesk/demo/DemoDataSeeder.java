package com.glowdesk.demo;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.config.GlowDeskProperties;
import com.glowdesk.modules.appointment.dto.AppointmentSaveRequest;
import com.glowdesk.modules.appointment.service.AppointmentService;
import com.glowdesk.modules.crm.dto.CustomerSaveRequest;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.crm.service.CrmService;
import com.glowdesk.modules.employee.dto.EmployeeSaveRequest;
import com.glowdesk.modules.employee.entity.EmpCommissionRule;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import com.glowdesk.modules.employee.mapper.EmpCommissionRuleMapper;
import com.glowdesk.modules.employee.service.EmployeeService;
import com.glowdesk.modules.finance.entity.FinCommissionRecord;
import com.glowdesk.modules.finance.mapper.FinCommissionRecordMapper;
import com.glowdesk.modules.finance.service.FinanceService;
import com.glowdesk.modules.inventory.dto.CategorySaveRequest;
import com.glowdesk.modules.inventory.dto.ProductSaveRequest;
import com.glowdesk.modules.inventory.dto.PurchaseSaveRequest;
import com.glowdesk.modules.inventory.entity.InvCategory;
import com.glowdesk.modules.inventory.entity.InvProduct;
import com.glowdesk.modules.inventory.service.InventoryService;
import com.glowdesk.modules.marketing.dto.ActivitySaveRequest;
import com.glowdesk.modules.marketing.dto.CouponSaveRequest;
import com.glowdesk.modules.marketing.entity.MktCoupon;
import com.glowdesk.modules.marketing.entity.MktCouponUser;
import com.glowdesk.modules.marketing.mapper.MktCouponUserMapper;
import com.glowdesk.modules.marketing.service.MarketingService;
import com.glowdesk.modules.member.dto.OpenCardRequest;
import com.glowdesk.modules.member.dto.RechargeRequest;
import com.glowdesk.modules.member.service.MemberService;
import com.glowdesk.modules.order.dto.OrderPayRequest;
import com.glowdesk.modules.order.dto.OrderSaveRequest;
import com.glowdesk.modules.order.entity.OrdOrder;
import com.glowdesk.modules.order.mapper.OrdOrderMapper;
import com.glowdesk.modules.order.service.OrderService;
import com.glowdesk.modules.payment.entity.PayTransaction;
import com.glowdesk.modules.payment.mapper.PayTransactionMapper;
import com.glowdesk.modules.report.service.ReportService;
import com.glowdesk.modules.service.dto.ServiceSaveRequest;
import com.glowdesk.modules.service.entity.SvcCategory;
import com.glowdesk.modules.service.entity.SvcService;
import com.glowdesk.modules.service.service.ServiceCatalogService;
import com.glowdesk.modules.tenant.dto.StoreSaveRequest;
import com.glowdesk.modules.tenant.dto.TenantCreateRequest;
import com.glowdesk.modules.tenant.entity.TenTenant;
import com.glowdesk.modules.tenant.entity.TenStore;
import com.glowdesk.modules.tenant.mapper.TenTenantMapper;
import com.glowdesk.modules.tenant.mapper.TenStoreMapper;
import com.glowdesk.modules.tenant.service.StoreService;
import com.glowdesk.modules.tenant.service.TenantService;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 演示数据初始化：仅在 glowdesk.demo.enabled=true 时启用。
 * 创建演示租户 DEMO / 演示账号 demo_admin / Glow@123456，并生成门店、服务、员工、客户、会员卡、
 * 预约、订单、优惠券、活动、回访任务与财务汇总等完整业务数据。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "glowdesk.demo.enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    public static final String DEMO_CODE = "DEMO";
    public static final String DEMO_ADMIN = "demo_admin";
    public static final String DEMO_PASSWORD = "Glow@123456";

    private final GlowDeskProperties properties;
    private final TenantService tenantService;
    private final DemoMapperHolder holders;
    private final StoreService storeService;
    private final ServiceCatalogService serviceCatalogService;
    private final EmployeeService employeeService;
    private final InventoryService inventoryService;
    private final MarketingService marketingService;
    private final MemberService memberService;
    private final CrmService crmService;
    private final AppointmentService appointmentService;
    private final OrderService orderService;
    private final FinanceService financeService;
    private final ReportService reportService;

    @Override
    public void run(String... args) {
        try {
            seed();
        } catch (Exception ex) {
            log.error("[demo] 演示数据初始化失败", ex);
        }
    }

    private void seed() {
        TenTenantMapper tenantMapper = holders.tenantMapper;
        TenTenant existing = tenantMapper.selectOne(new LambdaQueryWrapper<TenTenant>()
                .eq(TenTenant::getTenantCode, DEMO_CODE).last("LIMIT 1"));
        if (existing != null) {
            log.info("[demo] 演示租户 {} 已存在，跳过初始化", DEMO_CODE);
            return;
        }
        TenantCreateRequest req = new TenantCreateRequest();
        req.setTenantCode(DEMO_CODE);
        req.setName("GlowDesk 演示美业");
        req.setIndustry("BEAUTY");
        req.setContactName("林晓");
        req.setContactPhone("13900000001");
        req.setPlanId(3L);
        req.setMonths(12);
        req.setAdminUsername(DEMO_ADMIN);
        req.setAdminPassword(DEMO_PASSWORD);
        req.setAdminNickname("演示店长");
        tenantService.createTenant(req);
        TenTenant tenant = tenantMapper.selectOne(new LambdaQueryWrapper<TenTenant>()
                .eq(TenTenant::getTenantCode, DEMO_CODE).last("LIMIT 1"));
        if (tenant == null) {
            throw new IllegalStateException("创建演示租户失败");
        }
        log.info("[demo] 开始生成演示业务数据，租户 ID={}", tenant.getId());
        TenantContext.runAsTenant(tenant.getId(), () -> {
            try {
                seedTenant(tenant.getId());
                log.info("[demo] 演示业务数据生成完成，账号 {} / {}", DEMO_ADMIN, DEMO_PASSWORD);
            } catch (Exception ex) {
                log.error("[demo] 演示业务数据生成失败", ex);
            }
        });
    }

    private void seedTenant(Long tenantId) {
        Long tenant = TenantContext.getTenantId();
        // ---------- 门店 ----------
        List<TenStore> stores = holders.storeMapper.selectList(new LambdaQueryWrapper<TenStore>().orderByAsc(TenStore::getId));
        TenStore store1 = stores.get(0);
        Long store2Id = null;
        if (stores.size() < 2) {
            StoreSaveRequest sr = new StoreSaveRequest();
            sr.setStoreCode("S002");
            sr.setName("GlowDesk 万象城店");
            sr.setPhone("0571-88886666");
            sr.setAddress("杭州市上城区万象城 3F-308");
            sr.setOpenTime(LocalTime.of(9, 30));
            sr.setCloseTime(LocalTime.of(21, 30));
            sr.setDescription("连锁二店，主打轻奢护理与美甲美睫");
            sr.setStatus(1);
            TenStore store2 = storeService.create(sr);
            store2Id = store2.getId();
        }
        Long storeId = store1.getId();

        // ---------- 服务分类与服务项目 ----------
        List<SvcCategory> cats = serviceCatalogService.categories();
        Map<String, Long> catMap = new LinkedHashMap<>();
        if (cats.isEmpty()) {
            String[][] catDefs = {{"面部护理", "1"}, {"身体SPA", "2"}, {"美甲美睫", "3"}, {"轻医美", "4"}};
            for (String[] cd : catDefs) {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("name", cd[0]);
                body.put("sortOrder", Integer.parseInt(cd[1]));
                body.put("status", 1);
                SvcCategory c = serviceCatalogService.saveCategory(null, body);
                catMap.put(cd[0], c.getId());
            }
        } else {
            for (SvcCategory c : cats) {
                catMap.put(c.getName(), c.getId());
            }
        }
        Long catFace = catMap.getOrDefault("面部护理", cats.isEmpty() ? null : cats.get(0).getId());
        Long catBody = catMap.getOrDefault("身体SPA", catFace);
        Long catNail = catMap.getOrDefault("美甲美睫", catFace);
        Long catMed = catMap.getOrDefault("轻医美", catFace);

        List<SvcService> services = new ArrayList<>();
        if (serviceCatalogService.categories().isEmpty() || serviceCatalogService.page(null, null, null, 1, 1).getTotal() == 0) {
            Object[][] svcDefs = {
                    {catFace, "深层补水焕肤护理", 60, 298, 268, "小气泡深层清洁 + 玻尿酸补水导入 + 冰敷镇静"},
                    {catFace, "光子嫩肤提亮", 75, 598, 528, "光子嫩肤全模式，提亮肤色改善毛孔"},
                    {catFace, "舒缓修护敏感肌管理", 60, 398, 358, "针对敏感肌的舒缓修护疗程"},
                    {catBody, "全身经络舒缓SPA", 90, 498, 448, "精油开背 + 经络疏通 + 热石放松"},
                    {catBody, "肩颈深层放松", 45, 228, 198, "针对久坐人群的肩颈放松调理"},
                    {catNail, "日式纯色美甲", 60, 168, 148, "日式环保甲油胶，持久不掉色"},
                    {catNail, "自然嫁接美睫", 75, 238, 208, "日式单根嫁接，自然浓密"},
                    {catMed, "水光针基础补水", 50, 880, 780, "基础水光补水，改善干燥细纹"}
            };
            for (Object[] sd : svcDefs) {
                ServiceSaveRequest sreq = new ServiceSaveRequest();
                sreq.setCategoryId((Long) sd[0]);
                sreq.setName((String) sd[1]);
                sreq.setDurationMinutes((Integer) sd[2]);
                sreq.setStandardPrice(BigDecimal.valueOf((Integer) sd[3]));
                sreq.setMemberPrice(BigDecimal.valueOf((Integer) sd[4]));
                sreq.setDescription((String) sd[5]);
                sreq.setStatus(1);
                services.add(serviceCatalogService.create(sreq));
            }
        } else {
            services = holders.serviceSelectAll();
        }
        List<Long> svcIds = services.stream().map(SvcService::getId).toList();

        // ---------- 员工 ----------
        List<EmpEmployee> employees = new ArrayList<>();
        String[][] empDefs = {
                {"E001", "苏婉清", "FEMALE", "店长", "高级", "13800010001"},
                {"E002", "林诗涵", "FEMALE", "高级美容师", "高级", "13800010002"},
                {"E003", "陈梓萱", "FEMALE", "美容师", "中级", "13800010003"},
                {"E004", "周雅琪", "FEMALE", "美甲美睫师", "中级", "13800010004"},
                {"E005", "许明轩", "MALE", "理疗师", "中级", "13800010005"}
        };
        for (int i = 0; i < empDefs.length; i++) {
            String[] e = empDefs[i];
            EmployeeSaveRequest er = new EmployeeSaveRequest();
            er.setStoreId(i == 4 && store2Id != null ? store2Id : storeId);
            er.setEmployeeNo(e[0]);
            er.setName(e[1]);
            er.setGender(e[2]);
            er.setPosition(e[3]);
            er.setLevel(e[4]);
            er.setPhone(e[5]);
            er.setBaseSalary(BigDecimal.valueOf(4000 + i * 500));
            er.setHireDate(LocalDate.now().minusMonths(4 + i));
            er.setStatus(1);
            employees.add(employeeService.create(er));
        }
        List<Long> empIds = employees.stream().map(EmpEmployee::getId).toList();

        // ---------- 提成规则 ----------
        if (holders.ruleMapper.selectCount(null) == 0) {
            insertRule(tenant, "服务通用提成 10%", "PERCENT", "ALL", null, null, new BigDecimal("10"), BigDecimal.ZERO, 100);
            insertRule(tenant, "面部护理专项 15%", "PERCENT", "CATEGORY", catFace, null, new BigDecimal("15"), BigDecimal.ZERO, 50);
            insertRule(tenant, "轻医美项目 20%", "PERCENT", "CATEGORY", catMed, null, new BigDecimal("20"), BigDecimal.ZERO, 40);
            insertRule(tenant, "商品销售提成 8%", "PERCENT", "GOODS", null, null, new BigDecimal("8"), BigDecimal.ZERO, 100);
        }

        // ---------- 库存商品 ----------
        List<InvProduct> products = new ArrayList<>();
        if (inventoryService.productOptions(null, storeId).isEmpty()) {
            CategorySaveRequest ic = new CategorySaveRequest();
            ic.setName("院线护肤品");
            ic.setSortOrder(1);
            InvCategory invCat = inventoryService.saveCategory(null, ic);
            String[][] prodDefs = {
                    {"GD-P001", "玻尿酸补水精华液 30ml", "瓶", "30ml/瓶", "88", "268", "238"},
                    {"GD-P002", "舒缓修护面霜 50g", "瓶", "50g/瓶", "120", "398", "358"},
                    {"GD-P003", "医用冷敷贴 5片装", "盒", "5片/盒", "25", "98", "88"}
            };
            for (String[] pd : prodDefs) {
                ProductSaveRequest pr = new ProductSaveRequest();
                pr.setCategoryId(invCat.getId());
                pr.setName(pd[1]);
                pr.setSkuCode(pd[0]);
                pr.setUnit(pd[2]);
                pr.setSpec(pd[3]);
                pr.setCostPrice(new BigDecimal(pd[4]));
                pr.setRetailPrice(new BigDecimal(pd[5]));
                pr.setMemberPrice(new BigDecimal(pd[6]));
                pr.setStatus(1);
                products.add(inventoryService.saveProduct(null, pr));
            }
            PurchaseSaveRequest pur = new PurchaseSaveRequest();
            pur.setStoreId(storeId);
            pur.setRemark("演示期初采购入库");
            List<PurchaseSaveRequest.Item> pitems = new ArrayList<>();
            for (InvProduct p : products) {
                PurchaseSaveRequest.Item pi = new PurchaseSaveRequest.Item();
                pi.setProductId(p.getId());
                pi.setQuantity(80);
                pi.setCostPrice(p.getCostPrice());
                pitems.add(pi);
            }
            pur.setItems(pitems);
            Map<String, Object> purRes = inventoryService.createPurchase(pur);
            Object purObj = purRes.get("purchase");
            if (purObj instanceof com.glowdesk.modules.inventory.entity.InvPurchase ip) {
                inventoryService.confirmPurchase(ip.getId());
            }
        } else {
            List<Map<String, Object>> opts = inventoryService.productOptions(null, storeId);
            for (Map<String, Object> o : opts) {
                InvProduct p = new InvProduct();
                p.setId(((Number) o.get("id")).longValue());
                p.setName((String) o.get("name"));
                p.setRetailPrice(new BigDecimal(String.valueOf(o.get("retailPrice"))));
                p.setCostPrice(new BigDecimal(String.valueOf(o.get("costPrice"))));
                products.add(p);
            }
        }
        List<Long> productIds = products.stream().map(InvProduct::getId).toList();

        // ---------- 营销活动与优惠券 ----------
        if (marketingService.activityPage(null, "RECHARGE_GIFT", null, 1, 1).getTotal() == 0) {
            ActivitySaveRequest ar = new ActivitySaveRequest();
            ar.setName("储值有礼·多充多送");
            ar.setActivityType("RECHARGE_GIFT");
            ar.setDescription("充值满 1000 送 100，满 2000 送 300，满 5000 送 1000");
            Map<String, Object> rule = new LinkedHashMap<>();
            List<Map<String, Object>> tiers = new ArrayList<>();
            tiers.add(tier(1000, 100));
            tiers.add(tier(2000, 300));
            tiers.add(tier(5000, 1000));
            rule.put("tiers", tiers);
            ar.setRuleJson(rule);
            ar.setStartAt(TimeUtils.now().minusDays(10));
            ar.setEndAt(TimeUtils.now().plusDays(30));
            ar.setStatus(1);
            marketingService.saveActivity(null, ar);
        }
        if (marketingService.couponPage(null, null, null, 1, 1).getTotal() == 0) {
            CouponSaveRequest cr = new CouponSaveRequest();
            cr.setName("新客专享满 100 减 20");
            cr.setCouponType("FULL_REDUCTION");
            cr.setThresholdAmount(new BigDecimal("100"));
            cr.setReduceAmount(new BigDecimal("20"));
            cr.setScope("ALL");
            cr.setTotalCount(200);
            cr.setPerUserLimit(1);
            cr.setValidFrom(TimeUtils.now().minusDays(1));
            cr.setValidTo(TimeUtils.now().plusDays(30));
            cr.setApplicableCustomer("ALL");
            cr.setStatus(1);
            cr.setDescription("全场通用满减券");
            marketingService.saveCoupon(null, cr);

            CouponSaveRequest cr2 = new CouponSaveRequest();
            cr2.setName("面部护理 8.8 折券");
            cr2.setCouponType("DISCOUNT");
            cr2.setThresholdAmount(new BigDecimal("200"));
            cr2.setDiscountRate(new BigDecimal("88"));
            cr2.setMaxDiscount(new BigDecimal("100"));
            cr2.setScope("CATEGORY");
            cr2.setScopeIds(catFace == null ? List.of() : List.of(catFace));
            cr2.setTotalCount(100);
            cr2.setPerUserLimit(2);
            cr2.setValidFrom(TimeUtils.now().minusDays(1));
            cr2.setValidTo(TimeUtils.now().plusDays(30));
            cr2.setApplicableCustomer("ALL");
            cr2.setStatus(1);
            cr2.setDescription("面部护理分类可用折扣券");
            marketingService.saveCoupon(null, cr2);
        }

        // ---------- 客户 ----------
        List<Long> customerIds = new ArrayList<>();
        String[][] custDefs = {
                {"王雨桐", "13911110001", "FEMALE", "32", "WECHAT"},
                {"李佳宁", "13911110002", "FEMALE", "35", "DOUYIN"},
                {"张思瑶", "13911110003", "FEMALE", "40", "WALK_IN"},
                {"刘欣怡", "13911110004", "FEMALE", "28", "REFERRAL"},
                {"赵可馨", "13911110005", "FEMALE", "45", "WECHAT"},
                {"孙梦琪", "13911110006", "FEMALE", "50", "MEITUAN"},
                {"钱语嫣", "13911110007", "FEMALE", "36", "WECHAT"},
                {"周静怡", "13911110008", "FEMALE", "33", "WALK_IN"},
                {"吴诗雨", "13911110009", "FEMALE", "42", "DOUYIN"},
                {"郑晓彤", "13911110010", "FEMALE", "30", "REFERRAL"},
                {"冯嘉琪", "13911110011", "FEMALE", "55", "WECHAT"},
                {"陈雅静", "13911110012", "FEMALE", "38", "WALK_IN"}
        };
        for (int i = 0; i < custDefs.length; i++) {
            String[] c = custDefs[i];
            CustomerSaveRequest cu = new CustomerSaveRequest();
            cu.setStoreId(i % 4 == 3 && store2Id != null ? store2Id : storeId);
            cu.setName(c[0]);
            cu.setPhone(c[1]);
            cu.setGender(c[2]);
            LocalDate birthday = LocalDate.now().minusYears(Integer.parseInt(c[3])).minusDays((long) i * 37 % 300);
            if (i == 2) {
                birthday = LocalDate.of(1993, LocalDate.now().plusDays(3).getMonthValue(),
                        Math.min(28, LocalDate.now().plusDays(3).getDayOfMonth()));
            }
            cu.setBirthday(birthday);
            cu.setSource(c[4]);
            cu.setAdvisorId(empIds.get(i % 4));
            cu.setRemark("演示客户 " + (i + 1));
            Map<String, Object> created = crmService.createCustomer(cu);
            Long cid = ((Number) created.get("id")).longValue();
            customerIds.add(cid);
        }

        // ---------- 会员卡与充值 ----------
        Map<Long, Long> storedCardIds = new LinkedHashMap<>();
        Long timesCardId = null;
        if (memberService.cardPage(null, null, null, null, null, 1, 1).getTotal() == 0) {
            BigDecimal[] rcAmounts = {new BigDecimal("1000"), new BigDecimal("2000"), new BigDecimal("5000"), new BigDecimal("1500")};
            for (int i = 0; i < 4; i++) {
                OpenCardRequest oc = new OpenCardRequest();
                oc.setCustomerId(customerIds.get(i));
                oc.setCardType("STORED_VALUE");
                oc.setCardName("尊享储值卡");
                oc.setStoreId(storeId);
                if (i == 3) {
                    oc.setExpireAt(TimeUtils.now().plusDays(20));
                }
                oc.setRemark("演示开卡");
                Map<String, Object> cardRes = memberService.openCard(oc);
                Object cardObj = cardRes.get("card");
                Long cardId = ((com.glowdesk.modules.member.entity.MemCard) cardObj).getId();
                storedCardIds.put(customerIds.get(i), cardId);
                RechargeRequest rr = new RechargeRequest();
                rr.setCardId(cardId);
                rr.setAmount(rcAmounts[i]);
                rr.setPayChannel("CASH");
                rr.setIdempotentKey("demo-recharge-" + i);
                rr.setRemark("演示充值");
                memberService.recharge(rr);
            }
            OpenCardRequest tc = new OpenCardRequest();
            tc.setCustomerId(customerIds.get(4));
            tc.setCardType("TIMES");
            tc.setCardName("面部护理 10 次卡");
            tc.setStoreId(storeId);
            OpenCardRequest.Item titem = new OpenCardRequest.Item();
            titem.setServiceId(svcIds.get(0));
            titem.setTimes(10);
            tc.setItems(List.of(titem));
            Map<String, Object> tcRes = memberService.openCard(tc);
            timesCardId = ((com.glowdesk.modules.member.entity.MemCard) tcRes.get("card")).getId();
        }

        // ---------- 优惠券发放 ----------
        Long couponUserIdForCustomer0 = null;
        List<MktCoupon> coupons = holders.couponMapper.selectList(new LambdaQueryWrapper<MktCoupon>().orderByAsc(MktCoupon::getId));
        if (!coupons.isEmpty() && holders.couponUserMapper.selectCount(null) == 0) {
            marketingService.issueCoupon(coupons.get(0).getId(), List.of(customerIds.get(0), customerIds.get(1)));
            MktCouponUser first = holders.couponUserMapper.selectOne(new LambdaQueryWrapper<MktCouponUser>()
                    .eq(MktCouponUser::getCustomerId, customerIds.get(0))
                    .eq(MktCouponUser::getCouponId, coupons.get(0).getId()).last("LIMIT 1"));
            if (first != null) {
                couponUserIdForCustomer0 = first.getId();
            }
        }

        // ---------- 预约 ----------
        LocalDate today = TimeUtils.today();
        LocalTime[] slots = {LocalTime.of(10, 0), LocalTime.of(11, 30), LocalTime.of(14, 0), LocalTime.of(16, 0), LocalTime.of(17, 30)};
        Long confirmedAppId = null;
        for (int i = 0; i < 5; i++) {
            AppointmentSaveRequest ap = new AppointmentSaveRequest();
            ap.setCustomerId(customerIds.get(5 + i));
            ap.setServiceId(svcIds.get(i % svcIds.size()));
            ap.setEmployeeId(empIds.get(i % 4));
            ap.setStoreId(storeId);
            ap.setAppointDate(today);
            ap.setStartTime(slots[i]);
            ap.setSource("STORE");
            ap.setRemark("演示预约");
            Map<String, Object> appRes = appointmentService.create(ap);
            Long appId = ((Number) appRes.get("id")).longValue();
            if (i < 3) {
                appointmentService.changeStatus(appId, "CONFIRMED", null);
                if (i == 0) {
                    confirmedAppId = appId;
                }
            }
        }
        if (confirmedAppId != null) {
            try {
                appointmentService.changeStatus(confirmedAppId, "ARRIVED", null);
            } catch (Exception ignored) {
            }
        }
        for (int d = 1; d <= 3; d++) {
            for (int k = 0; k < 2; k++) {
                AppointmentSaveRequest ap = new AppointmentSaveRequest();
                ap.setCustomerId(customerIds.get(6 + d + k));
                ap.setServiceId(svcIds.get((d + k) % svcIds.size()));
                ap.setEmployeeId(empIds.get((d + k) % 4));
                ap.setStoreId(storeId);
                ap.setAppointDate(today.plusDays(d));
                ap.setStartTime(slots[(d + k) % slots.length]);
                ap.setSource("WECHAT");
                ap.setRemark("演示预约");
                Map<String, Object> appRes = appointmentService.create(ap);
                if (k == 0) {
                    appointmentService.changeStatus(((Number) appRes.get("id")).longValue(), "CONFIRMED", null);
                }
            }
        }

        // ---------- 历史订单 ----------
        AtomicInteger orderSeq = new AtomicInteger(0);
        // 订单 0：客户0，面部护理 + 商品，现金
        createPaidOrder(customerIds.get(0), storeId, empIds, svcIds, productIds, 0, "CASH", null, null, null, null, orderSeq);
        // 订单 1：客户0，面部护理，优惠券 + 积分，微信
        if (couponUserIdForCustomer0 != null) {
            createPaidOrder(customerIds.get(0), storeId, empIds, svcIds, productIds, 0, "WECHAT",
                    null, couponUserIdForCustomer0, 500, null, orderSeq);
        }
        // 订单 2：客户1，会员余额支付
        Long customer1Card = storedCardIds.get(customerIds.get(1));
        if (customer1Card != null) {
            createPaidOrder(customerIds.get(1), storeId, empIds, svcIds, productIds, 0, "MEMBER_BALANCE",
                    customer1Card, null, null, null, orderSeq);
        }
        // 订单 3：客户4，面部护理一次（第 1 个服务），次卡核销
        if (timesCardId != null) {
            createPaidOrder(customerIds.get(4), storeId, empIds, svcIds, productIds, 0, "TIMES_CARD",
                    timesCardId, null, null, 0, orderSeq);
        }
        // 历史订单（按天回溯）
        Object[][] hist = {
                {2, 1, 0, "ALIPAY", true}, {3, 1, 1, "CASH", false}, {5, 2, 0, "WECHAT", true},
                {6, 2, 2, "CASH", false}, {7, 3, 1, "ALIPAY", true}, {8, 4, 0, "CASH", false},
                {9, 5, 3, "WECHAT", true}, {10, 6, 0, "CASH", false}, {11, 7, 1, "BANK_CARD", false},
                {2, 8, 2, "WECHAT", true}, {3, 9, 0, "CASH", false}
        };
        for (Object[] h : hist) {
            int custIdx = (Integer) h[0];
            int dayOffset = (Integer) h[1];
            int svcIdx = (Integer) h[2];
            String channel = (String) h[3];
            boolean withGoods = Boolean.TRUE.equals(h[4]);
            createPaidOrder(customerIds.get(custIdx), storeId, empIds, svcIds, productIds, dayOffset, channel,
                    null, null, null, withGoods ? svcIdx : -1, orderSeq);
        }

        // ---------- 回访任务前置数据 ----------
        // 部分客户设置为 70 天前消费，便于生成沉睡客户回访任务
        OffsetDateTime longAgo = TimeUtils.now().minusDays(70);
        for (int i = 8; i < customerIds.size(); i++) {
            CrmCustomer c = holders.customerMapper.selectById(customerIds.get(i));
            if (c != null) {
                c.setLastConsumeAt(longAgo);
                c.setTotalConsumeAmount(c.getTotalConsumeAmount() == null ? new BigDecimal("300") : c.getTotalConsumeAmount());
                c.setTotalConsumeCount(c.getTotalConsumeCount() == null ? 1 : Math.max(1, c.getTotalConsumeCount()));
                c.setRegisterAt(TimeUtils.now().minusDays(60 + i));
                holders.customerMapper.updateById(c);
            }
        }
        for (int i = 0; i < 5; i++) {
            CrmCustomer c = holders.customerMapper.selectById(customerIds.get(i));
            if (c != null) {
                c.setRegisterAt(TimeUtils.now().minusDays(20 + i * 3L));
                holders.customerMapper.updateById(c);
            }
        }
        try {
            crmService.generateTasks();
        } catch (Exception ex) {
            log.warn("[demo] 生成回访任务失败: {}", ex.getMessage());
        }

        // ---------- 日汇总与财务结算 ----------
        try {
            for (int d = 0; d < 7; d++) {
                reportService.refreshDaily(storeId, today.minusDays(d));
            }
            financeService.generateFinanceSettlement("DAY", today.toString());
            financeService.generateFinanceSettlement("MONTH", YearMonth.from(today).toString());
            financeService.generateSettlements(YearMonth.from(today).toString());
        } catch (Exception ex) {
            log.warn("[demo] 生成报表/结算数据失败: {}", ex.getMessage());
        }
        if (store2Id != null) {
            log.info("[demo] 二店 ID={}, 客户/员工已部分分布", store2Id);
        }
    }

    private Map<String, Object> tier(int amount, int gift) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("amount", amount);
        m.put("gift", gift);
        return m;
    }

    private void insertRule(Long tenantId, String name, String ruleType, String targetType, Long targetId,
                            Long employeeId, BigDecimal rate, BigDecimal fixed, int priority) {
        EmpCommissionRule r = new EmpCommissionRule();
        r.setTenantId(tenantId);
        r.setRuleName(name);
        r.setRuleType(ruleType);
        r.setTargetType(targetType);
        r.setTargetId(targetId);
        r.setEmployeeId(employeeId);
        r.setRate(rate);
        r.setFixedAmount(fixed);
        r.setPriority(priority);
        r.setStatus(1);
        holders.ruleMapper.insert(r);
    }

    /**
     * 创建并支付一笔订单，然后按 dayOffset 回溯时间
     */
    private void createPaidOrder(Long customerId, Long storeId, List<Long> empIds, List<Long> svcIds, List<Long> productIds,
                                 int dayOffset, String channel, Long cardId, Long couponUserId, Integer pointsUsed,
                                 Integer extraSvcIdx, AtomicInteger seq) {
        try {
            int i = seq.getAndIncrement();
            OrderSaveRequest req = new OrderSaveRequest();
            req.setCustomerId(customerId);
            req.setStoreId(storeId);
            req.setCouponUserId(couponUserId);
            req.setPointsUsed(pointsUsed == null ? 0 : pointsUsed);
            req.setRemark("演示订单 #" + (i + 1));
            List<OrderSaveRequest.Item> items = new ArrayList<>();
            int svcIdx = dayOffset >= 0 ? (int) (Math.abs(customerId * 7 + dayOffset) % svcIds.size()) : 0;
            if (extraSvcIdx != null && extraSvcIdx >= 0) {
                svcIdx = extraSvcIdx;
            }
            OrderSaveRequest.Item svcItem = new OrderSaveRequest.Item();
            svcItem.setItemType("SERVICE");
            svcItem.setItemId(svcIds.get(svcIdx));
            svcItem.setQuantity(1);
            OrderSaveRequest.Staff st = new OrderSaveRequest.Staff();
            st.setEmployeeId(empIds.get(i % Math.min(4, empIds.size())));
            st.setShareRatio(BigDecimal.ONE);
            svcItem.setStaffs(List.of(st));
            items.add(svcItem);

            boolean addGoods = (i % 2 == 1) && !productIds.isEmpty() && extraSvcIdx == null;
            if (addGoods) {
                OrderSaveRequest.Item g = new OrderSaveRequest.Item();
                g.setItemType("GOODS");
                g.setItemId(productIds.get(i % productIds.size()));
                g.setQuantity(1 + (i % 2));
                OrderSaveRequest.Staff gs = new OrderSaveRequest.Staff();
                gs.setEmployeeId(empIds.get(0));
                gs.setShareRatio(BigDecimal.ONE);
                g.setStaffs(List.of(gs));
                items.add(g);
            }
            req.setItems(items);
            Map<String, Object> created = orderService.create(req);
            OrdOrder order = (OrdOrder) created.get("order");
            if (order == null) {
                return;
            }
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> orderItems = (List<Map<String, Object>>) created.get("items");
            BigDecimal receivable = order.getReceivableAmount();

            OrderPayRequest pay = new OrderPayRequest();
            pay.setIdempotentKey("demo-pay-" + UUID.randomUUID());
            OrderPayRequest.Part part = new OrderPayRequest.Part();
            part.setChannel(channel);
            part.setAmount(receivable);
            if ("MEMBER_BALANCE".equals(channel)) {
                part.setCardId(cardId);
            } else if ("TIMES_CARD".equals(channel)) {
                part.setCardId(cardId);
                part.setOrderItemId(((Number) orderItems.get(0).get("id")).longValue());
            }
            pay.setParts(List.of(part));
            orderService.pay(order.getId(), pay);

            if (dayOffset > 0) {
                OffsetDateTime ts = TimeUtils.now().minusDays(dayOffset)
                        .withHour(10 + (i % 8)).withMinute((i * 13) % 60).withSecond(0).withNano(0);
                OrdOrder upd = holders.orderMapper.selectById(order.getId());
                upd.setCreatedAt(ts);
                upd.setPaidAt(ts);
                upd.setUpdatedAt(ts);
                holders.orderMapper.updateById(upd);
                for (PayTransaction tx : holders.payTxMapper.selectList(new LambdaQueryWrapper<PayTransaction>()
                        .eq(PayTransaction::getOrderId, order.getId()))) {
                    tx.setCreatedAt(ts);
                    tx.setPaidAt(ts);
                    holders.payTxMapper.updateById(tx);
                }
                for (FinCommissionRecord r : holders.commissionRecordMapper.selectList(new LambdaQueryWrapper<FinCommissionRecord>()
                        .eq(FinCommissionRecord::getOrderId, order.getId()))) {
                    r.setCreatedAt(ts);
                    r.setUpdatedAt(ts);
                    holders.commissionRecordMapper.updateById(r);
                }
            }
        } catch (Exception ex) {
            log.warn("[demo] 创建演示订单失败（已跳过）：{}", ex.getMessage());
        }
    }
}
