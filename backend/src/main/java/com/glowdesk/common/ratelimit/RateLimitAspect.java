package com.glowdesk.common.ratelimit;

import com.glowdesk.common.exception.BizException;
import com.glowdesk.common.util.WebUtils;
import com.glowdesk.tenant.TenantContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;

@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private final StringRedisTemplate redis;

    @Around("@annotation(rateLimit)")
    public Object around(ProceedingJoinPoint pjp, RateLimit rateLimit) throws Throwable {
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        String base = rateLimit.key().isBlank()
                ? signature.getDeclaringType().getSimpleName() + "." + signature.getName()
                : rateLimit.key();
        String subject;
        if (rateLimit.byUser() && TenantContext.getUserId() != null) {
            subject = "u" + TenantContext.getUserId();
        } else {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            HttpServletRequest request = attrs == null ? null : attrs.getRequest();
            subject = "ip" + WebUtils.clientIp(request);
        }
        Long tenantId = TenantContext.getTenantId();
        String key = "gd:t" + (tenantId == null ? "0" : tenantId) + ":ratelimit:" + base + ":" + subject;
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1) {
            redis.expire(key, Duration.ofSeconds(rateLimit.windowSeconds()));
        }
        if (count != null && count > rateLimit.limit()) {
            throw new BizException(429, HttpStatus.TOO_MANY_REQUESTS, "操作过于频繁，请稍后再试");
        }
        return pjp.proceed();
    }
}
