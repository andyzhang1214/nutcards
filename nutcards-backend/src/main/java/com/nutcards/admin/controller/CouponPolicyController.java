package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.CouponPolicy;
import com.nutcards.admin.service.AuditService;
import com.nutcards.admin.service.CouponPolicyService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 优惠券发放策略（仅管理员）：读取/更新策略、一键给全部会员发券。
 */
@RestController
@RequestMapping("/api/coupon-policy")
@RequiredArgsConstructor
public class CouponPolicyController {

    private final CouponPolicyService policyService;
    private final AuditService auditService;

    private void requireAdmin(HttpServletRequest request) {
        Object role = request.getAttribute("authRole");
        if (!"ADMIN".equals(role)) {
            throw new IllegalArgumentException("仅管理员可操作");
        }
    }

    /** 全部策略（后台设置页回显） */
    @GetMapping
    public ApiResult<List<CouponPolicy>> all(HttpServletRequest request) {
        requireAdmin(request);
        return ApiResult.ok(policyService.all());
    }

    /** 更新策略（register_coupon / broadcast_coupon） */
    @PutMapping("/{key}")
    public ApiResult<CouponPolicy> update(@PathVariable String key,
                                          @RequestBody CouponPolicy req,
                                          HttpServletRequest request) {
        requireAdmin(request);
        CouponPolicy saved = policyService.update(key, req);
        String admin = (String) request.getAttribute("authUser");
        auditService.record(admin, "COUPON_POLICY_UPDATE", key,
                (req.isEnabled() ? "启用 " : "停用 ") + saved.getCouponType() + "=" + saved.getCouponValue());
        return ApiResult.ok(saved);
    }

    /** 一键给全部会员发券（按管理员 body 传入参数发券，可选；不传则用数据库 broadcast 策略） */
    @PostMapping("/broadcast")
    public ApiResult<Map<String, Object>> broadcast(@RequestBody(required = false) Map<String, Object> body,
                                                   HttpServletRequest request) {
        requireAdmin(request);
        String admin = (String) request.getAttribute("authUser");
        int count = policyService.broadcast(body);
        auditService.record(admin, "COUPON_BROADCAST", "-", "给全部会员发券，共 " + count + " 张");
        return ApiResult.ok(Map.of("count", count));
    }
}
