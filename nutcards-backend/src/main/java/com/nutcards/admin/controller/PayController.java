package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.dto.UnifiedOrderReq;
import com.nutcards.admin.service.PayService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Scanner;

@RestController
@RequestMapping("/api/pay")
@RequiredArgsConstructor
public class PayController {

    private final PayService payService;

    /** 统一下单（需登录）：返回 orderNo，演示环境额外返回 demo=true */
    @PostMapping("/unifiedorder")
    public ApiResult<Map<String, Object>> unifiedOrder(@RequestBody UnifiedOrderReq req,
                                                       HttpServletRequest request) {
        String openid = (String) request.getAttribute("authUser");
        return ApiResult.ok(payService.unifiedOrder(req, openid));
    }

    /** 现场消费下单（需登录）：按金额支付，不发次卡，支持优惠券（仅限普通消费/无限制） */
    @PostMapping("/spot")
    public ApiResult<Map<String, Object>> spot(@RequestBody Map<String, Object> body,
                                               HttpServletRequest request) {
        String openid = (String) request.getAttribute("authUser");
        Object a = body.get("amount");
        int amount = a instanceof Number ? ((Number) a).intValue() : 0;
        Object cc = body.get("couponCode");
        String couponCode = cc instanceof String ? (String) cc : null;
        return ApiResult.ok(payService.spotOrder(amount, couponCode, openid));
    }

    /** 微信异步通知（公开）：幂等处理，返回微信 SUCCESS XML */
    @PostMapping(value = "/notify", produces = "application/xml;charset=UTF-8")
    public String notify(HttpServletRequest request) {
        try (Scanner s = new Scanner(request.getInputStream(), "UTF-8").useDelimiter("\\A")) {
            String xml = s.hasNext() ? s.next() : "";
            return payService.handleNotify(xml);
        } catch (Exception e) {
            return "<xml><return_code><![CDATA[FAIL]]></return_code></xml>";
        }
    }

    /** 演示环境：模拟支付成功（前端 demo 模式支付后回调用） */
    @PostMapping("/simulate")
    public ApiResult<Void> simulate(@RequestBody Map<String, String> body) {
        String orderNo = body.get("orderNo");
        if (orderNo == null || orderNo.isBlank()) return ApiResult.fail("缺少 orderNo");
        payService.simulatePaid(orderNo);
        return ApiResult.ok(null);
    }
}
