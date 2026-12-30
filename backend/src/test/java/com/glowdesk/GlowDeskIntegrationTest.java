package com.glowdesk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.glowdesk.tenant.TenantContext;
import com.glowdesk.modules.crm.service.CrmService;
import com.glowdesk.modules.member.service.MemberService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 关键业务集成测试（基于真实 PostgreSQL + Redis）：
 * 1. 多租户数据隔离
 * 2. 角色权限（RBAC）校验
 * 3. 并发预约时间冲突（409）
 * 4. 会员充值幂等与并发余额扣减不透支
 * 5. 退款后提成自动冲回
 * 6. 定时任务依赖的日报刷新逻辑
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"glowdesk.demo.enabled=false", "glowdesk.scheduler.enabled=false"})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GlowDeskIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CrmService crmService;

    @Autowired
    private MemberService memberService;

    private String platformToken;
    private String tokenA;
    private String tokenB;
    private Long tenantA;
    private Long tenantB;
    private Long storeA;
    private Long storeB;
    private Long employeeA;
    private Long serviceA;
    private String suffix;
    private final List<String> createdTenantAdmin = new ArrayList<>();

    // ======================== 基础数据准备 ========================

    @BeforeAll
    void setUp() throws Exception {
        suffix = String.valueOf(System.currentTimeMillis() % 100000000L);
        platformToken = login("platform_admin", "Admin@123456");

        JsonNode plans = ok(call(HttpMethod.GET, "/api/platform/plans", null, platformToken));
        assertTrue(plans.size() > 0, "平台至少应存在一个套餐");
        long planId = plans.get(0).get("id").asLong();

        String codeA = "ITA" + suffix;
        String adminA = "it_admin_a_" + suffix;
        tenantA = createTenant(codeA, "集成测试租户A" + suffix, planId, adminA, "Admin@123456");
        tokenA = login(adminA, "Admin@123456");
        storeA = firstStoreId(tokenA);

        String codeB = "ITB" + suffix;
        String adminB = "it_admin_b_" + suffix;
        tenantB = createTenant(codeB, "集成测试租户B" + suffix, planId, adminB, "Admin@123456");
        tokenB = login(adminB, "Admin@123456");
        storeB = firstStoreId(tokenB);

        // 租户 A：服务分类 + 服务项目（600 元）+ 员工 + 提成规则
        JsonNode cat = ok(call(HttpMethod.POST, "/api/services/categories",
                Map.of("name", "测试分类", "sortOrder", 1, "status", 1), tokenA, storeA));
        long categoryId = cat.get("id").asLong();
        JsonNode svc = ok(call(HttpMethod.POST, "/api/services", Map.of(
                "categoryId", categoryId,
                "name", "集成测试护理项目",
                "durationMinutes", 60,
                "standardPrice", 600,
                "memberPrice", 540,
                "status", 1
        ), tokenA, storeA));
        serviceA = svc.get("id").asLong();

        JsonNode emp = ok(call(HttpMethod.POST, "/api/employees", Map.of(
                "storeId", storeA,
                "name", "测试美容师",
                "gender", "FEMALE",
                "phone", "139" + String.format("%08d", Long.parseLong(suffix)),
                "position", "美容师",
                "level", "高级",
                "status", 1
        ), tokenA, storeA));
        employeeA = emp.get("id").asLong();

        ok(call(HttpMethod.POST, "/api/finance/commission-rules", Map.of(
                "ruleName", "全场 10% 提成",
                "ruleType", "PERCENT",
                "targetType", "ALL",
                "rate", 10,
                "priority", 10,
                "status", 1
        ), tokenA, storeA));
    }

    // ======================== 1. 多租户隔离 & 2. RBAC ========================

    @Test
    void multiTenantIsolationAndRbac() throws Exception {
        String phone = uniquePhone();
        long customerA = createCustomer(tokenA, storeA, "租户A客户", phone);

        // 租户 B 列表/详情均不可见租户 A 的客户
        JsonNode listB = ok(call(HttpMethod.GET, "/api/crm/customers?keyword=" + phone + "&page=1&size=10", null, tokenB, storeB));
        assertEquals(0, listB.get("total").asLong(), "租户 B 不应查询到租户 A 的客户");
        ResponseEntity<String> detailByB = call(HttpMethod.GET, "/api/crm/customers/" + customerA, null, tokenB, storeB);
        assertEquals(404, detailByB.getStatusCode().value(), "租户 B 访问租户 A 客户详情应返回 404");
        // 租户 B 订单列表为空（租户 A 的订单不可见）
        JsonNode ordersB = ok(call(HttpMethod.GET, "/api/orders?page=1&size=10", null, tokenB, storeB));
        assertEquals(0, ordersB.get("total").asLong(), "租户 B 不应看到租户 A 的订单");

        // 租户 A 可以正常查看自己的客户
        JsonNode detailA = ok(call(HttpMethod.GET, "/api/crm/customers/" + customerA, null, tokenA, storeA));
        assertEquals("租户A客户", detailA.get("customer").get("name").asText());

        // 收银员角色：允许订单/驾驶舱，禁止用户管理与服务编辑、退款审核
        JsonNode roles = ok(call(HttpMethod.GET, "/api/system/roles", null, tokenA, storeA));
        Long cashierRoleId = null;
        for (JsonNode r : roles) {
            if ("CASHIER".equals(r.get("roleCode").asText())) {
                cashierRoleId = r.get("id").asLong();
            }
        }
        assertNotNull(cashierRoleId, "应存在 CASHIER 角色");
        String cashierName = "it_cashier_" + suffix;
        ok(call(HttpMethod.POST, "/api/system/users", Map.of(
                "username", cashierName,
                "password", "Cashier@123456",
                "nickname", "集成测试收银员",
                "status", 1,
                "roleIds", List.of(cashierRoleId),
                "storeIds", List.of(storeA)
        ), tokenA, storeA));
        String cashierToken = login(cashierName, "Cashier@123456");
        JsonNode cashierMe = ok(call(HttpMethod.GET, "/api/auth/me", null, cashierToken));
        long cashierStore = cashierMe.get("stores").get(0).get("id").asLong();

        assertEquals(403, call(HttpMethod.GET, "/api/system/users?page=1&size=5", null, cashierToken, cashierStore).getStatusCode().value(),
                "收银员访问用户管理应 403");
        assertEquals(403, call(HttpMethod.POST, "/api/services", Map.of(
                "name", "越权服务", "categoryId", 1, "durationMinutes", 30,
                "standardPrice", 100, "memberPrice", 80, "status", 1
        ), cashierToken, cashierStore).getStatusCode().value(), "收银员新增服务应 403");
        assertEquals(403, call(HttpMethod.POST, "/api/refunds/1/audit", Map.of("approve", true), cashierToken, cashierStore).getStatusCode().value(),
                "收银员审核退款应 403");
        assertEquals(200, call(HttpMethod.GET, "/api/orders?page=1&size=5", null, cashierToken, cashierStore).getStatusCode().value(),
                "收银员应可查询订单");
        assertEquals(200, call(HttpMethod.GET, "/api/reports/dashboard", null, cashierToken, cashierStore).getStatusCode().value(),
                "收银员应可查看驾驶舱");
    }

    // ======================== 3. 并发预约冲突 ========================

    @Test
    void concurrentAppointmentConflict() throws Exception {
        String phone = uniquePhone();
        long customerId = createCustomer(tokenA, storeA, "预约并发客户", phone);
        String date = LocalDate.now().plusDays(45).toString();
        Map<String, Object> body = Map.of(
                "customerId", customerId,
                "serviceId", serviceA,
                "employeeId", employeeA,
                "storeId", storeA,
                "appointDate", date,
                "startTime", "10:00:00"
        );

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return call(HttpMethod.POST, "/api/appointments", body, tokenA, storeA).getStatusCode().value();
            }));
        }
        start.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> f : futures) {
            codes.add(f.get(20, TimeUnit.SECONDS));
        }
        pool.shutdownNow();

        long success = codes.stream().filter(c -> c == 200).count();
        long conflict = codes.stream().filter(c -> c == 409).count();
        assertEquals(1, success, "同一员工同一时段并发预约只能成功 1 个，结果=" + codes);
        assertEquals(1, conflict, "另一个并发预约应返回 409 冲突，结果=" + codes);

        // 串行再次预约同一时段仍冲突
        assertEquals(409, call(HttpMethod.POST, "/api/appointments", body, tokenA, storeA).getStatusCode().value(),
                "重复预约同一时段应返回 409");
    }

    // ======================== 4. 充值幂等 + 并发余额不透支 ========================

    @Test
    void rechargeIdempotencyAndConcurrentBalanceSpend() throws Exception {
        String phone = uniquePhone();
        long customerId = createCustomer(tokenA, storeA, "余额并发客户", phone);
        JsonNode opened = ok(call(HttpMethod.POST, "/api/member/cards", Map.of(
                "customerId", customerId, "cardType", "STORED_VALUE", "cardName", "并发测试储值卡", "storeId", storeA
        ), tokenA, storeA));
        long cardId = opened.get("card").get("id").asLong();

        String rechargeKey = "it-rc-" + suffix + "-" + System.nanoTime();
        JsonNode rc1 = ok(call(HttpMethod.POST, "/api/member/cards/" + cardId + "/recharge", Map.of(
                "amount", 1000, "payChannel", "CASH", "idempotentKey", rechargeKey
        ), tokenA, storeA));
        assertEquals(0, new BigDecimal("1000").compareTo(rc1.get("card").get("balance").decimalValue()),
                "充值 1000 后余额应为 1000（租户无满赠活动）");
        JsonNode rc2 = ok(call(HttpMethod.POST, "/api/member/cards/" + cardId + "/recharge", Map.of(
                "amount", 1000, "payChannel", "CASH", "idempotentKey", rechargeKey
        ), tokenA, storeA));
        assertTrue(rc2.path("duplicated").asBoolean(false), "相同幂等键重复充值应返回 duplicated");
        JsonNode cardAfterRc = ok(call(HttpMethod.GET, "/api/member/cards/" + cardId, null, tokenA, storeA));
        assertEquals(0, new BigDecimal("1000").compareTo(cardAfterRc.get("card").get("balance").decimalValue()),
                "重复充值不应重复入账");

        // 两笔 600 元订单并发使用同一张 1000 元余额卡支付，只允许成功一笔，余额不得为负
        long order1 = createServiceOrder(customerId, "并发余额订单1");
        long order2 = createServiceOrder(customerId, "并发余额订单2");
        String payKey1 = "it-pay1-" + System.nanoTime();
        String payKey2 = "it-pay2-" + System.nanoTime();
        Map<String, Object> payBody1 = Map.of("idempotentKey", payKey1, "parts", List.of(
                Map.of("channel", "MEMBER_BALANCE", "amount", 600, "cardId", cardId)));
        Map<String, Object> payBody2 = Map.of("idempotentKey", payKey2, "parts", List.of(
                Map.of("channel", "MEMBER_BALANCE", "amount", 600, "cardId", cardId)));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<Integer> f1 = pool.submit(() -> {
            start.await(5, TimeUnit.SECONDS);
            return call(HttpMethod.POST, "/api/orders/" + order1 + "/pay", payBody1, tokenA, storeA).getStatusCode().value();
        });
        Future<Integer> f2 = pool.submit(() -> {
            start.await(5, TimeUnit.SECONDS);
            return call(HttpMethod.POST, "/api/orders/" + order2 + "/pay", payBody2, tokenA, storeA).getStatusCode().value();
        });
        start.countDown();
        int c1 = f1.get(20, TimeUnit.SECONDS);
        int c2 = f2.get(20, TimeUnit.SECONDS);
        pool.shutdownNow();

        long paidCount = (c1 == 200 ? 1 : 0) + (c2 == 200 ? 1 : 0);
        assertEquals(1, paidCount, "1000 元余额并发支付两笔 600 元订单只应成功一笔，结果=" + c1 + "," + c2);
        assertTrue((c1 == 200 && c2 == 400) || (c1 == 400 && c2 == 200), "失败的一笔应返回 400 余额不足，结果=" + c1 + "," + c2);

        JsonNode cardFinal = ok(call(HttpMethod.GET, "/api/member/cards/" + cardId, null, tokenA, storeA));
        BigDecimal balance = cardFinal.get("card").get("balance").decimalValue();
        assertEquals(0, new BigDecimal("400").compareTo(balance), "并发扣减后余额应为 400，实际=" + balance);
        assertTrue(balance.compareTo(BigDecimal.ZERO) >= 0, "会员余额不得为负");
    }

    // ======================== 5. 退款自动冲回提成 ========================

    @Test
    void refundReversesCommission() throws Exception {
        long customerId = createCustomer(tokenA, storeA, "退款提成客户", uniquePhone());
        long orderId = createServiceOrder(customerId, "退款冲回提成订单");
        JsonNode paid = ok(call(HttpMethod.POST, "/api/orders/" + orderId + "/pay", Map.of(
                "idempotentKey", "it-rf-pay-" + System.nanoTime(),
                "parts", List.of(Map.of("channel", "CASH", "amount", 600))
        ), tokenA, storeA));
        assertEquals("PAID", paid.get("order").get("status").asText());
        JsonNode commissions = paid.get("commissions");
        assertTrue(commissions.size() > 0, "支付完成后应生成提成记录");
        BigDecimal commissionTotal = BigDecimal.ZERO;
        for (JsonNode c : commissions) {
            commissionTotal = commissionTotal.add(c.get("commissionAmount").decimalValue());
        }
        assertEquals(0, new BigDecimal("60").compareTo(commissionTotal), "600 元按 10% 提成应为 60 元");

        // 申请部分退款 300 并审核通过
        JsonNode applied = ok(call(HttpMethod.POST, "/api/refunds/apply?orderId=" + orderId, Map.of(
                "amount", 300, "reason", "集成测试部分退款", "idempotentKey", "it-rf-" + System.nanoTime()
        ), tokenA, storeA));
        assertEquals("PENDING", applied.get("refund").get("status").asText(), "退款申请初始状态应为 PENDING");
        long refundId = applied.get("refund").get("id").asLong();

        // 未审核前订单与提成不变
        JsonNode beforeAudit = ok(call(HttpMethod.GET, "/api/orders/" + orderId, null, tokenA, storeA));
        assertEquals("PAID", beforeAudit.get("order").get("status").asText(), "未审核通过前订单状态不应变化");

        JsonNode audited = ok(call(HttpMethod.POST, "/api/refunds/" + refundId + "/audit", Map.of(
                "approve", true, "auditRemark", "同意"
        ), tokenA, storeA));
        assertEquals("SUCCESS", audited.get("refund").get("status").asText(), "审核通过后退款状态应为 SUCCESS");
        assertTrue(audited.get("legs").size() > 0, "退款应生成原路退回分摊");

        JsonNode orderAfter = ok(call(HttpMethod.GET, "/api/orders/" + orderId, null, tokenA, storeA));
        assertEquals("PARTIAL_REFUNDED", orderAfter.get("order").get("status").asText());
        assertEquals(0, new BigDecimal("300").compareTo(orderAfter.get("order").get("refundedAmount").decimalValue()));

        // 提成冲回：30 元（负数调整，不新建结算单）
        JsonNode adjusts = ok(call(HttpMethod.GET, "/api/finance/adjusts?page=1&size=50", null, tokenA, storeA));
        BigDecimal reversal = BigDecimal.ZERO;
        int reversalCount = 0;
        for (JsonNode a : adjusts.get("records")) {
            if (a.hasNonNull("orderId") && a.get("orderId").asLong() == orderId) {
                reversal = reversal.add(a.get("amount").decimalValue());
                if ("REFUND_REVERSAL".equals(a.path("adjustType").asText())) {
                    reversalCount++;
                }
            }
        }
        assertTrue(reversalCount > 0, "应生成 REFUND_REVERSAL 提成冲回记录");
        assertEquals(0, new BigDecimal("-30").compareTo(reversal.setScale(2)), "300 元退款按 10% 应冲回提成 -30 元，实际=" + reversal);
    }

    // ======================== 6. 定时任务依赖逻辑 ========================

    @Test
    void scheduledJobsUnderlyingLogic() throws Exception {
        // 回访任务生成与过期卡处理不应抛出异常（定时任务在 TenantContext.runAsTenant 内直接调用这些方法）
        TenantContext.runAsTenant(tenantA, () -> crmService.generateTasks());
        memberService.expireCards(tenantA);

        // 当日产生一笔已收款订单后刷新日报，应生成当日汇总
        long customerId = createCustomer(tokenA, storeA, "日报测试客户", uniquePhone());
        long orderId = createServiceOrder(customerId, "日报测试订单");
        ok(call(HttpMethod.POST, "/api/orders/" + orderId + "/pay", Map.of(
                "idempotentKey", "it-daily-pay-" + System.nanoTime(),
                "parts", List.of(Map.of("channel", "CASH", "amount", 600))
        ), tokenA, storeA));

        String today = LocalDate.now().toString();
        ok(call(HttpMethod.POST, "/api/reports/refresh?date=" + today, null, tokenA, storeA));
        JsonNode daily = ok(call(HttpMethod.GET, "/api/reports/daily?dateFrom=" + today + "&dateTo=" + today + "&page=1&size=20", null, tokenA, storeA));
        boolean found = false;
        for (JsonNode row : daily.get("records")) {
            if (row.get("storeId").asLong() == storeA) {
                found = true;
                assertTrue(row.get("revenue").decimalValue().compareTo(new BigDecimal("600")) >= 0,
                        "日报营业收入应不少于 600，实际=" + row.get("revenue"));
                assertTrue(row.get("orderCount").asInt() >= 1, "日报订单数应不少于 1");
            }
        }
        assertTrue(found, "应生成租户 A 门店的当日日报记录");
    }

    // ======================== 工具方法 ========================

    private long createTenant(String code, String name, long planId, String adminUsername, String adminPassword) throws Exception {
        JsonNode created = ok(call(HttpMethod.POST, "/api/platform/tenants", Map.of(
                "tenantCode", code,
                "name", name,
                "industry", "美容美发",
                "contactName", "集成测试",
                "contactPhone", "13800000000",
                "planId", planId,
                "months", 12,
                "adminUsername", adminUsername,
                "adminPassword", adminPassword,
                "adminNickname", "集成测试管理员"
        ), platformToken));
        long tenantId = created.get("id").asLong();
        createdTenantAdmin.add(adminUsername);
        // 平台直接创建的租户已为 ACTIVE 且已初始化默认数据，无需审核
        return tenantId;
    }

    private String login(String username, String password) throws Exception {
        JsonNode data = ok(call(HttpMethod.POST, "/api/auth/login", Map.of("username", username, "password", password), null));
        return data.get("accessToken").asText();
    }

    private Long firstStoreId(String token) throws Exception {
        JsonNode stores = ok(call(HttpMethod.GET, "/api/stores/options", null, token));
        assertTrue(stores.size() > 0, "租户应至少有一个门店");
        return stores.get(0).get("id").asLong();
    }

    private long createCustomer(String token, long storeId, String name, String phone) throws Exception {
        JsonNode created = ok(call(HttpMethod.POST, "/api/crm/customers", Map.of(
                "storeId", storeId,
                "name", name,
                "phone", phone,
                "gender", "FEMALE",
                "source", "自然到店"
        ), token, storeId));
        return created.get("id").asLong();
    }

    private long createServiceOrder(long customerId, String remark) throws Exception {
        JsonNode created = ok(call(HttpMethod.POST, "/api/orders", Map.of(
                "customerId", customerId,
                "storeId", storeA,
                "remark", remark,
                "items", List.of(Map.of(
                        "itemType", "SERVICE",
                        "itemId", serviceA,
                        "quantity", 1,
                        "staffs", List.of(Map.of("employeeId", employeeA, "shareRatio", 1))
                ))
        ), tokenA, storeA));
        JsonNode order = created.get("order");
        assertEquals(0, new BigDecimal("600").compareTo(order.get("receivableAmount").decimalValue()),
                "新客无折扣时订单应收应为 600");
        return order.get("id").asLong();
    }

    private String uniquePhone() {
        long n = (System.nanoTime() % 100000000L + 100000000L) % 100000000L;
        return "139" + String.format("%08d", n);
    }

    private ResponseEntity<String> call(HttpMethod method, String path, Object body, String token) {
        return call(method, path, body, token, null);
    }

    private ResponseEntity<String> call(HttpMethod method, String path, Object body, String token, Long storeId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        if (storeId != null) {
            headers.set("X-Store-Id", String.valueOf(storeId));
        }
        HttpEntity<Object> entity = new HttpEntity<>(body, headers);
        return rest.exchange(path, method, entity, String.class);
    }

    private JsonNode ok(ResponseEntity<String> response) throws Exception {
        assertEquals(200, response.getStatusCode().value(), "HTTP 状态应为 200，响应=" + response.getBody());
        JsonNode root = objectMapper.readTree(response.getBody());
        assertEquals(0, root.path("code").asInt(-1), "业务返回码应为 0，响应=" + response.getBody());
        return root.get("data");
    }
}
