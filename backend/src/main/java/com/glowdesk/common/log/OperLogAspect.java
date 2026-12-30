package com.glowdesk.common.log;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.glowdesk.common.util.MaskUtil;
import com.glowdesk.common.util.WebUtils;
import com.glowdesk.modules.system.entity.SysOperLog;
import com.glowdesk.modules.system.mapper.SysOperLogMapper;
import com.glowdesk.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/**
 * 操作审计：记录业务变更操作，敏感字段（密码、Token）脱敏后存储。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperLogAspect {

    private final SysOperLogMapper operLogMapper;
    private final ObjectMapper objectMapper;

    @Around("@annotation(operLog)")
    public Object around(ProceedingJoinPoint pjp, OperLog operLog) throws Throwable {
        long start = System.currentTimeMillis();
        Throwable error = null;
        try {
            return pjp.proceed();
        } catch (Throwable ex) {
            error = ex;
            throw ex;
        } finally {
            try {
                save(pjp, operLog, System.currentTimeMillis() - start, error);
            } catch (Exception ex) {
                log.warn("保存操作日志失败: {}", ex.getMessage());
            }
        }
    }

    private void save(ProceedingJoinPoint pjp, OperLog operLog, long cost, Throwable error) {
        SysOperLog entity = new SysOperLog();
        entity.setTenantId(TenantContext.getTenantId());
        entity.setUserId(TenantContext.getUserId());
        entity.setUsername(TenantContext.getUsername());
        entity.setModule(operLog.module());
        entity.setOperation(operLog.operation());
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        entity.setMethod(signature.getDeclaringType().getSimpleName() + "." + signature.getName());
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            HttpServletRequest request = attrs.getRequest();
            entity.setRequestUri(request.getRequestURI());
            entity.setRequestMethod(request.getMethod());
            entity.setIp(WebUtils.clientIp(request));
        }
        entity.setRequestParams(MaskUtil.sanitize(serializeArgs(pjp.getArgs())));
        entity.setStatus(error == null ? "SUCCESS" : "FAIL");
        if (error != null) {
            String msg = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
            entity.setErrorMsg(msg.length() > 450 ? msg.substring(0, 450) : msg);
        }
        entity.setCostMs(cost);
        entity.setCreatedAt(com.glowdesk.common.util.TimeUtils.now());
        operLogMapper.insert(entity);
    }

    private String serializeArgs(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        List<Object> loggable = new ArrayList<>();
        for (Object arg : args) {
            if (arg == null || arg instanceof HttpServletRequest || arg instanceof HttpServletResponse
                    || arg instanceof MultipartFile || arg instanceof MultipartFile[]) {
                continue;
            }
            loggable.add(arg);
        }
        if (loggable.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(loggable);
        } catch (Exception ex) {
            return "[unserializable]";
        }
    }
}
