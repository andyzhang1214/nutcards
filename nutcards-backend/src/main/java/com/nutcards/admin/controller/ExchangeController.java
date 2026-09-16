package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.service.ExchangeService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 卡券兑换（需登录）：优惠券券码 / 次卡套餐兑换码 */
@RestController
@RequestMapping("/api/exchange")
@RequiredArgsConstructor
public class ExchangeController {

    private final ExchangeService exchangeService;

    @PostMapping
    public ApiResult<Map<String, Object>> exchange(@RequestBody Map<String, String> body,
                                                   HttpServletRequest request) {
        String openid = (String) request.getAttribute("authUser");
        if (openid == null) return ApiResult.fail("请先登录");
        return ApiResult.ok(exchangeService.exchange(body.get("code"), openid));
    }
}
