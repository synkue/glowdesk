package com.glowdesk.modules.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.TimeUtils;
import com.glowdesk.modules.ai.dto.AiConfigSaveRequest;
import com.glowdesk.modules.ai.entity.AiCallLog;
import com.glowdesk.modules.ai.entity.AiConfig;
import com.glowdesk.modules.ai.entity.AiCustomerInsight;
import com.glowdesk.modules.ai.mapper.AiCallLogMapper;
import com.glowdesk.modules.ai.mapper.AiConfigMapper;
import com.glowdesk.modules.ai.mapper.AiCustomerInsightMapper;
import com.glowdesk.modules.appointment.entity.AppAppointment;
import com.glowdesk.modules.appointment.mapper.AppAppointmentMapper;
import com.glowdesk.modules.crm.entity.CrmCustomer;
import com.glowdesk.modules.crm.mapper.CrmCustomerMapper;
import com.glowdesk.modules.member.entity.MemCard;
import com.glowdesk.modules.member.mapper.MemCardMapper;
import com.glowdesk.modules.report.service.ReportService;
import com.glowdesk.modules.system.service.SystemConfigService;
import com.glowdesk.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiService {

    private final AiConfigMapper configMapper;
    private final AiCallLogMapper callLogMapper;
    private final AiCustomerInsightMapper insightMapper;
    private final CrmCustomerMapper customerMapper;
    private final MemCardMapper cardMapper;
    private final AppAppointmentMapper appointmentMapper;
    private final ReportService reportService;
    private final SystemConfigService configService;
    private final ObjectMapper objectMapper;

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    // ======================== 配置 ========================

    public AiConfig getConfig() {
        AiConfig cfg = configMapper.selectOne(new LambdaQueryWrapper<AiConfig>().last("LIMIT 1"));
        if (cfg == null) {
            cfg = new AiConfig();
            cfg.setProvider("OPENAI_COMPATIBLE");
            cfg.setBaseUrl("https://api.deepseek.com/v1");
            cfg.setModel("deepseek-chat");
            cfg.setApiKeyEnv("GLOWDESK_AI_API_KEY");
            cfg.setTimeoutMs(30000);
            cfg.setInputPricePer1k(BigDecimal.ZERO);
            cfg.setOutputPricePer1k(BigDecimal.ZERO);
            cfg.setEnabled(false);
        }
        return cfg;
    }

    @Transactional(rollbackFor = Exception.class)
    public AiConfig updateConfig(AiConfigSaveRequest req) {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new BizException(400, "缺少租户上下文");
        }
        AiConfig cfg = configMapper.selectOne(new LambdaQueryWrapper<AiConfig>().last("LIMIT 1"));
        boolean isNew = cfg == null;
        if (isNew) {
            cfg = new AiConfig();
            cfg.setTenantId(tenantId);
        }
        cfg.setProvider(StringUtils.hasText(req.getProvider()) ? req.getProvider().trim().toUpperCase() : "OPENAI_COMPATIBLE");
        cfg.setBaseUrl(req.getBaseUrl().trim());
        cfg.setModel(req.getModel().trim());
        cfg.setApiKeyEnv(StringUtils.hasText(req.getApiKeyEnv()) ? req.getApiKeyEnv().trim() : "GLOWDESK_AI_API_KEY");
        cfg.setTimeoutMs(req.getTimeoutMs() == null || req.getTimeoutMs() < 1000 ? 30000 : Math.min(req.getTimeoutMs(), 120000));
        cfg.setInputPricePer1k(req.getInputPricePer1k() == null ? BigDecimal.ZERO : req.getInputPricePer1k());
        cfg.setOutputPricePer1k(req.getOutputPricePer1k() == null ? BigDecimal.ZERO : req.getOutputPricePer1k());
        cfg.setEnabled(Boolean.TRUE.equals(req.getEnabled()));
        if (isNew) {
            configMapper.insert(cfg);
        } else {
            configMapper.updateById(cfg);
        }
        return cfg;
    }

    // ======================== 规则引擎：客户洞察 ========================

    public static class InsightResult {
        public int score;
        public String level;
        public Map<String, Object> portrait = new LinkedHashMap<>();
        public String summary;
        public String advice;
    }

    private InsightResult evaluate(CrmCustomer c, List<MemCard> cards, long upcomingAppointments) {
        OffsetDateTime now = TimeUtils.now();
        InsightResult r = new InsightResult();
        long daysSince;
        if (c.getLastConsumeAt() != null) {
            daysSince = Math.max(0, Duration.between(c.getLastConsumeAt(), now).toDays());
        } else if (c.getRegisterAt() != null) {
            daysSince = Math.max(0, Duration.between(c.getRegisterAt(), now).toDays());
        } else {
            daysSince = 0;
        }
        int sleepDays = Math.max(15, configService.getInt("customer.sleep_days", 60));
        int count = c.getTotalConsumeCount() == null ? 0 : c.getTotalConsumeCount();
        int score;
        if (c.getLastConsumeAt() == null) {
            score = count > 0 ? 60 : 75;
        } else {
            score = (int) Math.round(Math.min(1.0, (double) daysSince / sleepDays) * 90);
        }
        BigDecimal activeBalance = cards.stream()
                .filter(k -> "ACTIVE".equals(k.getStatus()))
                .map(k -> nz(k.getBalance())).reduce(BigDecimal.ZERO, BigDecimal::add);
        long activeCards = cards.stream().filter(k -> "ACTIVE".equals(k.getStatus())).count();
        if (activeBalance.compareTo(BigDecimal.ZERO) > 0) {
            score -= 12;
        }
        if (upcomingAppointments > 0) {
            score -= 25;
        }
        if (count >= 5) {
            score -= 5;
        }
        score = Math.max(0, Math.min(100, score));
        String level = score >= 70 ? "HIGH" : (score >= 40 ? "MEDIUM" : "LOW");
        r.score = score;
        r.level = level;

        r.portrait.put("customerId", c.getId());
        r.portrait.put("name", c.getName());
        r.portrait.put("phone", c.getPhone());
        r.portrait.put("totalConsumeAmount", nz(c.getTotalConsumeAmount()).setScale(2, RoundingMode.HALF_UP));
        r.portrait.put("totalConsumeCount", count);
        r.portrait.put("points", c.getPoints() == null ? 0 : c.getPoints());
        r.portrait.put("balance", nz(c.getBalance()).setScale(2, RoundingMode.HALF_UP));
        r.portrait.put("activeCards", activeCards);
        r.portrait.put("activeCardBalance", activeBalance.setScale(2, RoundingMode.HALF_UP));
        r.portrait.put("daysSinceLastConsume", daysSince);
        r.portrait.put("upcomingAppointments", upcomingAppointments);
        r.portrait.put("sleepThresholdDays", sleepDays);

        StringBuilder summary = new StringBuilder();
        summary.append("客户").append(c.getName())
                .append("累计消费 ").append(nz(c.getTotalConsumeAmount()).setScale(2, RoundingMode.HALF_UP).toPlainString()).append(" 元，到店 ")
                .append(count).append(" 次");
        if (c.getLastConsumeAt() != null) {
            summary.append("，最近一次消费在 ").append(daysSince).append(" 天前（")
                    .append(c.getLastConsumeAt().atZoneSameInstant(TimeUtils.ZONE).format(DATE_TIME)).append("）");
        } else {
            summary.append("，暂无消费记录");
        }
        summary.append("；卡内余额 ").append(activeBalance.setScale(2, RoundingMode.HALF_UP).toPlainString()).append(" 元，积分 ")
                .append(c.getPoints() == null ? 0 : c.getPoints()).append(" 分");
        if (upcomingAppointments > 0) {
            summary.append("，近期有 ").append(upcomingAppointments).append(" 个待到店预约");
        }
        summary.append("。");
        r.summary = summary.toString();

        StringBuilder advice = new StringBuilder();
        if ("HIGH".equals(level)) {
            advice.append("流失风险高：超过 ").append(Math.max(daysSince, sleepDays)).append(" 天未到店，建议 3 天内由专属顾问电话回访，")
                    .append("可定向发放满减唤醒券或赠送一次体验项目，并了解上次服务满意度。");
        } else if ("MEDIUM".equals(level)) {
            advice.append("流失风险中等：").append(daysSince).append(" 天未到店，建议 1 周内通过微信/短信关怀回访，")
                    .append("结合季节护理主题推荐合适套餐，提醒积分与卡内余额权益。");
        } else {
            advice.append("客户活跃度良好，建议保持常规回访节奏，")
                    .append("可在生日或会员日推送专属权益，鼓励储值升级与转介绍。");
        }
        if (activeBalance.compareTo(BigDecimal.ZERO) > 0) {
            advice.append(" 卡内尚有余额 ").append(activeBalance.setScale(2, RoundingMode.HALF_UP).toPlainString()).append(" 元，可提醒尽快预约使用。");
        }
        r.advice = advice.toString();
        return r;
    }

    private long upcomingAppointments(Long customerId) {
        return appointmentMapper.selectCount(new LambdaQueryWrapper<AppAppointment>()
                .eq(AppAppointment::getCustomerId, customerId)
                .ge(AppAppointment::getAppointDate, TimeUtils.today())
                .in(AppAppointment::getStatus, List.of("PENDING", "CONFIRMED", "ARRIVED")));
    }

    @Transactional(rollbackFor = Exception.class)
    public AiCustomerInsight analyzeCustomer(Long customerId, boolean useLlm) {
        Long tenantId = TenantContext.getTenantId();
        CrmCustomer c = customerId == null ? null : customerMapper.selectById(customerId);
        if (c == null) {
            throw new BizException(404, "客户不存在");
        }
        List<MemCard> cards = cardMapper.selectList(new LambdaQueryWrapper<MemCard>().eq(MemCard::getCustomerId, customerId));
        long upcoming = upcomingAppointments(customerId);
        InsightResult r = evaluate(c, cards, upcoming);
        String model = "RULE_ENGINE";

        if (useLlm) {
            LlmResult llm = callLlm("CUSTOMER_INSIGHT",
                    "你是一名资深美业门店运营顾问，请根据客户画像给出简洁、可执行的中文回访建议，不超过 150 字。",
                    r.summary + "\n客户画像：" + r.portrait + "\n初步评估流失风险：" + r.level + "（" + r.score + " 分）。请给出回访策略。");
            if (llm.success && StringUtils.hasText(llm.content)) {
                r.advice = llm.content.trim();
                model = llm.model == null ? "LLM" : llm.model;
            }
        }

        AiCustomerInsight insight = insightMapper.selectOne(new LambdaQueryWrapper<AiCustomerInsight>()
                .eq(AiCustomerInsight::getCustomerId, customerId).last("LIMIT 1"));
        boolean isNew = insight == null;
        if (isNew) {
            insight = new AiCustomerInsight();
            insight.setTenantId(tenantId);
            insight.setCustomerId(customerId);
            insight.setCreatedAt(TimeUtils.now());
        }
        insight.setChurnRiskScore(r.score);
        insight.setChurnRiskLevel(r.level);
        insight.setPortraitJson(r.portrait);
        insight.setInsightSummary(r.summary);
        insight.setFollowUpAdvice(r.advice);
        insight.setModel(model);
        insight.setGeneratedAt(TimeUtils.now());
        insight.setUpdatedAt(TimeUtils.now());
        if (isNew) {
            insightMapper.insert(insight);
        } else {
            insightMapper.updateById(insight);
        }
        return insight;
    }

    public AiCustomerInsight getCustomerInsight(Long customerId) {
        AiCustomerInsight insight = insightMapper.selectOne(new LambdaQueryWrapper<AiCustomerInsight>()
                .eq(AiCustomerInsight::getCustomerId, customerId).last("LIMIT 1"));
        if (insight != null) {
            return insight;
        }
        return analyzeCustomer(customerId, false);
    }

    public List<Map<String, Object>> churnCustomers(Integer limit) {
        int top = limit == null ? 20 : Math.max(1, Math.min(limit, 100));
        List<CrmCustomer> customers = customerMapper.selectList(new LambdaQueryWrapper<CrmCustomer>()
                .eq(CrmCustomer::getStatus, 1).last("LIMIT 500"));
        if (customers.isEmpty()) {
            return List.of();
        }
        Map<Long, List<MemCard>> cardMap = cardMapper.selectList(new LambdaQueryWrapper<MemCard>()
                        .in(MemCard::getCustomerId, customers.stream().map(CrmCustomer::getId).toList()))
                .stream().collect(Collectors.groupingBy(MemCard::getCustomerId));
        List<AppAppointment> upcomingApps = appointmentMapper.selectList(new LambdaQueryWrapper<AppAppointment>()
                .in(AppAppointment::getCustomerId, customers.stream().map(CrmCustomer::getId).toList())
                .ge(AppAppointment::getAppointDate, TimeUtils.today())
                .in(AppAppointment::getStatus, List.of("PENDING", "CONFIRMED", "ARRIVED")));
        Map<Long, Long> appCount = upcomingApps.stream().collect(Collectors.groupingBy(AppAppointment::getCustomerId, Collectors.counting()));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (CrmCustomer c : customers) {
            InsightResult r = evaluate(c, cardMap.getOrDefault(c.getId(), List.of()), appCount.getOrDefault(c.getId(), 0L));
            Map<String, Object> m = new LinkedHashMap<>(r.portrait);
            m.put("churnRiskScore", r.score);
            m.put("churnRiskLevel", r.level);
            m.put("insightSummary", r.summary);
            m.put("followUpAdvice", r.advice);
            rows.add(m);
        }
        rows.sort((a, b) -> Integer.compare((Integer) b.get("churnRiskScore"), (Integer) a.get("churnRiskScore")));
        return rows.size() > top ? new ArrayList<>(rows.subList(0, top)) : rows;
    }

    // ======================== 经营诊断 ========================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> diagnosis(Boolean useLlm, Long storeId) {
        Long sid = storeId != null ? storeId : TenantContext.getStoreId();
        Map<String, Object> dash = reportService.dashboard(sid, 7);
        @SuppressWarnings("unchecked")
        Map<String, Object> today = (Map<String, Object>) dash.get("today");
        @SuppressWarnings("unchecked")
        Map<String, Object> month = (Map<String, Object>) dash.get("month");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> trend = (List<Map<String, Object>>) dash.get("trend");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> topServices = (List<Map<String, Object>>) dash.get("topServices");
        BigDecimal todayRevenue = (BigDecimal) today.get("revenue");
        BigDecimal monthRevenue = (BigDecimal) month.get("revenue");
        int orderCountToday = (Integer) today.get("orderCount");
        long lowStock = ((Number) dash.get("lowStockCount")).longValue();
        long pendingTasks = ((Number) dash.get("pendingVisitTasks")).longValue();
        long totalCustomers = ((Number) dash.get("totalCustomers")).longValue();

        BigDecimal weekRevenue = trend.stream().map(t -> (BigDecimal) t.get("revenue")).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal avgDaily = trend.isEmpty() ? BigDecimal.ZERO
                : weekRevenue.divide(BigDecimal.valueOf(trend.size()), 2, RoundingMode.HALF_UP);
        List<Map<String, Object>> highChurn = churnCustomers(50);
        long highRisk = highChurn.stream().filter(m -> "HIGH".equals(m.get("churnRiskLevel"))).count();
        long mediumRisk = highChurn.stream().filter(m -> "MEDIUM".equals(m.get("churnRiskLevel"))).count();

        List<String> highlights = new ArrayList<>();
        highlights.add("今日实收 " + todayRevenue.toPlainString() + " 元，订单 " + orderCountToday + " 笔；"
                + (avgDaily.compareTo(BigDecimal.ZERO) > 0 && todayRevenue.compareTo(avgDaily) >= 0 ? "高于" : "低于")
                + "近 7 日日均 " + avgDaily.toPlainString() + " 元。");
        highlights.add("本月累计营收 " + monthRevenue.setScale(2, RoundingMode.HALF_UP).toPlainString() + " 元，订单 "
                + month.get("orderCount") + " 笔，客单价 " + month.get("avgOrderAmount") + " 元。");
        if (!topServices.isEmpty()) {
            highlights.add("本月热销项目：「" + topServices.get(0).get("name") + "」贡献 "
                    + topServices.get(0).get("amount") + " 元。");
        }
        highlights.add("当前客户 " + totalCustomers + " 位，其中高流失风险 " + highRisk + " 位、中风险 " + mediumRisk + " 位。");

        List<String> suggestions = new ArrayList<>();
        if (highRisk > 0) {
            suggestions.add("优先安排顾问对 " + highRisk + " 位高流失风险客户进行电话/微信回访，可搭配定向唤醒优惠券提升复购。");
        }
        if (pendingTasks > 0) {
            suggestions.add("有 " + pendingTasks + " 条回访任务待处理，建议今日内分配给顾问完成。");
        }
        if (lowStock > 0) {
            suggestions.add("有 " + lowStock + " 个商品库存低于安全库存，请及时补货，避免影响收银销售。");
        }
        if (!topServices.isEmpty()) {
            suggestions.add("围绕热销项目「" + topServices.get(0).get("name") + "」设计套餐/次卡组合，提升客单价与锁客能力。");
        }
        if (avgDaily.compareTo(BigDecimal.ZERO) > 0 && todayRevenue.compareTo(avgDaily) < 0) {
            suggestions.add("今日营收低于近 7 日日均，可检查预约到店率并通过会员日/储值赠送活动拉动业绩。");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("经营指标整体平稳，建议持续做好回访与会员权益运营，关注客户结构升级。");
        }

        String summary = "近 7 日门店营收 " + weekRevenue.setScale(2, RoundingMode.HALF_UP).toPlainString() + " 元，日均 "
                + avgDaily.toPlainString() + " 元；本月累计营收 " + monthRevenue.setScale(2, RoundingMode.HALF_UP).toPlainString()
                + " 元。整体经营" + (highRisk > 0 || lowStock > 0 ? "存在可优化空间，建议重点关注客户留存与库存管理。" : "态势良好，建议保持当前节奏并深挖会员价值。");
        String model = "RULE_ENGINE";
        if (Boolean.TRUE.equals(useLlm)) {
            LlmResult llm = callLlm("BUSINESS_DIAGNOSIS",
                    "你是一名美业连锁门店经营顾问，请基于以下数据用中文给出简洁的经营诊断与 3 条可执行建议，不超过 250 字。",
                    "摘要：" + summary + "\n要点：" + highlights + "\n初步建议：" + suggestions);
            if (llm.success && StringUtils.hasText(llm.content)) {
                summary = llm.content.trim();
                model = llm.model == null ? "LLM" : llm.model;
            }
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("generatedAt", TimeUtils.now());
        resp.put("model", model);
        resp.put("summary", summary);
        resp.put("highlights", highlights);
        resp.put("suggestions", suggestions);
        resp.put("highRiskCustomers", highRisk);
        resp.put("mediumRiskCustomers", mediumRisk);
        return resp;
    }

    // ======================== 大模型调用（OpenAI 兼容） ========================

    public static class LlmResult {
        public boolean success;
        public String content;
        public String error;
        public String model;
        public int promptTokens;
        public int completionTokens;
        public int totalTokens;
    }

    public LlmResult callLlm(String scene, String systemPrompt, String userPrompt) {
        LlmResult result = new LlmResult();
        AiConfig cfg = getConfig();
        result.model = cfg.getModel();
        String apiKey = cfg.getApiKeyEnv() == null ? null : System.getenv(cfg.getApiKeyEnv());
        if (!Boolean.TRUE.equals(cfg.getEnabled())) {
            result.error = "AI 功能未启用，请在 AI 配置中开启";
            logCall(scene, cfg, 0, 0, 0, BigDecimal.ZERO, "SKIPPED", result.error, 0);
            return result;
        }
        if (!StringUtils.hasText(apiKey)) {
            result.error = "未配置 AI API Key 环境变量：" + cfg.getApiKeyEnv();
            logCall(scene, cfg, 0, 0, 0, BigDecimal.ZERO, "SKIPPED", result.error, 0);
            return result;
        }
        long begin = System.currentTimeMillis();
        try {
            String baseUrl = cfg.getBaseUrl() == null ? "" : cfg.getBaseUrl().replaceAll("/+$", "");
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", cfg.getModel());
            List<Map<String, String>> messages = new ArrayList<>();
            messages.add(Map.of("role", "system", "content", systemPrompt == null ? "" : systemPrompt));
            messages.add(Map.of("role", "user", "content", userPrompt == null ? "" : userPrompt));
            body.put("messages", messages);
            body.put("temperature", 0.4);
            String payload = objectMapper.writeValueAsString(body);
            int timeout = cfg.getTimeoutMs() == null ? 30000 : cfg.getTimeoutMs();
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(Math.min(timeout, 10000))).build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofMillis(timeout))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> resp = client.send(request, HttpResponse.BodyHandlers.ofString());
            int latency = (int) (System.currentTimeMillis() - begin);
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                String err = "AI 接口返回 HTTP " + resp.statusCode() + "：" + truncate(resp.body(), 300);
                result.error = err;
                logCall(scene, cfg, 0, 0, 0, BigDecimal.ZERO, "FAILED", err, latency);
                return result;
            }
            JsonNode root = objectMapper.readTree(resp.body());
            JsonNode choices = root.path("choices");
            if (choices.isArray() && !choices.isEmpty()) {
                result.content = choices.get(0).path("message").path("content").asText(null);
            }
            JsonNode usage = root.path("usage");
            result.promptTokens = usage.path("prompt_tokens").asInt(0);
            result.completionTokens = usage.path("completion_tokens").asInt(0);
            result.totalTokens = usage.path("total_tokens").asInt(result.promptTokens + result.completionTokens);
            BigDecimal cost = BigDecimal.valueOf(result.promptTokens).divide(BigDecimal.valueOf(1000), 6, RoundingMode.HALF_UP)
                    .multiply(nz(cfg.getInputPricePer1k()))
                    .add(BigDecimal.valueOf(result.completionTokens).divide(BigDecimal.valueOf(1000), 6, RoundingMode.HALF_UP)
                            .multiply(nz(cfg.getOutputPricePer1k())))
                    .setScale(6, RoundingMode.HALF_UP);
            result.success = StringUtils.hasText(result.content);
            if (!result.success) {
                result.error = "AI 返回内容为空";
            }
            logCall(scene, cfg, result.promptTokens, result.completionTokens, result.totalTokens, cost,
                    result.success ? "SUCCESS" : "FAILED", result.error, latency);        } catch (Exception ex) {
            int latency = (int) (System.currentTimeMillis() - begin);
            result.error = "AI 调用失败：" + ex.getClass().getSimpleName() + " " + truncate(ex.getMessage(), 200);
            logCall(scene, cfg, 0, 0, 0, BigDecimal.ZERO, "FAILED", result.error, latency);
        }
        return result;
    }

    private void logCall(String scene, AiConfig cfg, int promptTokens, int completionTokens, int totalTokens,
                         BigDecimal cost, String status, String errorMsg, int latencyMs) {
        AiCallLog log = new AiCallLog();
        log.setTenantId(TenantContext.getTenantId());
        log.setUserId(TenantContext.getUserId());
        log.setScene(scene);
        log.setProvider(cfg.getProvider());
        log.setModel(cfg.getModel());
        log.setPromptTokens(promptTokens);
        log.setCompletionTokens(completionTokens);
        log.setTotalTokens(totalTokens);
        log.setCost(cost);
        log.setStatus(status);
        log.setErrorMsg(errorMsg == null ? null : truncate(errorMsg, 500));
        log.setLatencyMs(latencyMs);
        log.setCreatedAt(TimeUtils.now());
        callLogMapper.insert(log);
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    public PageResult<AiCallLog> callLogPage(String scene, String status, long page, long size) {
        LambdaQueryWrapper<AiCallLog> qw = new LambdaQueryWrapper<AiCallLog>()
                .eq(StringUtils.hasText(scene), AiCallLog::getScene, scene)
                .eq(StringUtils.hasText(status), AiCallLog::getStatus, status)
                .orderByDesc(AiCallLog::getId);
        Page<AiCallLog> p = callLogMapper.selectPage(new Page<>(page, size), qw);
        return new PageResult<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize(), p.getPages());
    }

    public Map<String, Object> overview() {
        Map<String, Object> resp = new LinkedHashMap<>();
        AiConfig cfg = getConfig();
        boolean hasKey = cfg.getApiKeyEnv() != null && StringUtils.hasText(System.getenv(cfg.getApiKeyEnv()));
        Map<String, Object> cfgView = new LinkedHashMap<>();
        cfgView.put("provider", cfg.getProvider());
        cfgView.put("baseUrl", cfg.getBaseUrl());
        cfgView.put("model", cfg.getModel());
        cfgView.put("apiKeyEnv", cfg.getApiKeyEnv());
        cfgView.put("apiKeyConfigured", hasKey);
        cfgView.put("timeoutMs", cfg.getTimeoutMs());
        cfgView.put("inputPricePer1k", cfg.getInputPricePer1k());
        cfgView.put("outputPricePer1k", cfg.getOutputPricePer1k());
        cfgView.put("enabled", cfg.getEnabled());
        resp.put("config", cfgView);
        resp.put("llmAvailable", Boolean.TRUE.equals(cfg.getEnabled()) && hasKey);
        Long totalCalls = callLogMapper.selectCount(null);
        resp.put("totalCalls", totalCalls == null ? 0 : totalCalls);
        return resp;
    }

    @SuppressWarnings("unused")
    private static Set<Long> distinct(List<Long> ids) {
        return ids.stream().filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
