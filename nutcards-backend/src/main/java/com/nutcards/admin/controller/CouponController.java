package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.dto.GrantCouponReq;
import com.nutcards.admin.entity.Coupon;
import com.nutcards.admin.service.CouponService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    /** 我的优惠券 + 可领取券（需登录） */
    @GetMapping("/mine")
    public ApiResult<Map<String, Object>> mine(HttpServletRequest request) {
        String openid = (String) request.getAttribute("authUser");
        return ApiResult.ok(couponService.mine(openid));
    }

    /** 领取优惠券（需登录） */
    @PostMapping("/claim")
    public ApiResult<Coupon> claim(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String openid = (String) request.getAttribute("authUser");
        String code = body.get("code");
        if (code == null || code.isBlank()) return ApiResult.fail("缺少券码");
        return ApiResult.ok(couponService.claim(code, openid));
    }

    /** 管理员发放优惠券 */
    @PostMapping
    public ApiResult<Coupon> grant(@RequestBody GrantCouponReq req, HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        return ApiResult.ok(couponService.grant(req, admin));
    }

    /** 管理员编辑优惠券：名称/类型/门槛/金额/有效期 */
    @PutMapping("/{id}")
    public ApiResult<Coupon> update(@PathVariable Long id, @RequestBody GrantCouponReq req,
                                    HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        return ApiResult.ok(couponService.update(id, req, admin));
    }

    /** 管理员删除优惠券 */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        couponService.delete(id, admin);
        return ApiResult.ok(null);
    }

    /** 后台「卡券发送」：直接给指定用户发放一张优惠券（仅管理员） */
    @PostMapping("/grant-to-user")
    public ApiResult<Coupon> grantToUser(@RequestBody GrantCouponReq req, HttpServletRequest request) {
        Object role = request.getAttribute("authRole");
        if (!"ADMIN".equals(role)) return ApiResult.fail("仅管理员可操作");
        String admin = (String) request.getAttribute("authUser");
        return ApiResult.ok(couponService.grantToUser(req, admin));
    }

    /** 管理员列表（分页，按 id 倒序） */
    @GetMapping
    public ApiResult<org.springframework.data.domain.Page<Coupon>> list(@RequestParam(required = false) Long storeId,
                                                                        @RequestParam(defaultValue = "0") int page,
                                                                        @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(couponService.list(storeId, org.springframework.data.domain.PageRequest.of(
                page, size, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id"))));
    }
}
