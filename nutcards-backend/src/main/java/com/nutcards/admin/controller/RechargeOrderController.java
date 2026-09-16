package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.RechargeOrder;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.RechargeOrderRepository;
import com.nutcards.admin.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 用户充值订单查询接口 */
@RestController
@RequestMapping("/api/recharge-orders")
@RequiredArgsConstructor
public class RechargeOrderController {

    private final RechargeOrderRepository orderRepository;
    private final UserRepository userRepository;

    /**
     * 当前登录用户的充值记录：只显示次卡的成功充值/兑换（PAID 且非现场消费），按创建时间倒序。
     * 从 JWT 拿 openid 再查 user -> orders。
     */
    @GetMapping("/mine")
    public ApiResult<List<RechargeOrder>> mine(HttpServletRequest request) {
        String openid = (String) request.getAttribute("authUser");
        if (openid == null) return ApiResult.fail("请先登录");
        User user = userRepository.findByOpenid(openid).orElse(null);
        if (user == null) return ApiResult.ok(List.of());
        List<RechargeOrder> orders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        orders = orders.stream()
                .filter(o -> "PAID".equals(o.getPayStatus()) && !"现场消费".equals(o.getCardName()))
                .collect(java.util.stream.Collectors.toList());
        return ApiResult.ok(orders);
    }

    /**
     * 后台：查看指定会员的全部充值订单（购买 + 兑换券），仅管理员。
     * 微信支付记录 = 其中 transactionId 非空且已支付的行（前端过滤）。
     */
    @GetMapping("/user/{userId}")
    public ApiResult<Page<RechargeOrder>> byUser(@PathVariable Long userId,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "10") int size,
                                                 HttpServletRequest request) {
        String role = (String) request.getAttribute("authRole");
        if (!"ADMIN".equals(role)) return ApiResult.fail("仅管理员可查看");
        return ApiResult.ok(orderRepository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(page, size)));
    }

    /** 后台：该会员的微信支付成功记录（PAID 且含流水号），分页 */
    @GetMapping("/user/{userId}/paid")
    public ApiResult<Page<RechargeOrder>> byUserPaid(@PathVariable Long userId,
                                                     @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "10") int size,
                                                     HttpServletRequest request) {
        String role = (String) request.getAttribute("authRole");
        if (!"ADMIN".equals(role)) return ApiResult.fail("仅管理员可查看");
        return ApiResult.ok(orderRepository.findByUserIdAndPayStatusAndTransactionIdIsNotNullOrderByCreatedAtDesc(userId, "PAID", PageRequest.of(page, size)));
    }
}