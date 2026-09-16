package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.dto.CardProductReq;
import com.nutcards.admin.entity.CardProduct;
import com.nutcards.admin.service.CardProductService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/card-products")
@RequiredArgsConstructor
public class CardProductController {

    private final CardProductService cardProductService;

    /** 套餐列表（公开，小程序充值面板用；?status=ACTIVE 只取启用项） */
    @GetMapping
    public ApiResult<List<CardProduct>> list(@RequestParam(required = false) String status) {
        return ApiResult.ok(cardProductService.list(status));
    }

    @GetMapping("/{id}")
    public ApiResult<CardProduct> get(@PathVariable Long id) {
        return ApiResult.ok(cardProductService.get(id));
    }

    /** 新建套餐（需登录；读接口已公开，写接口在此手动校验） */
    @PostMapping
    public ApiResult<CardProduct> create(@RequestBody CardProductReq req, HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        if (admin == null) return ApiResult.fail("请先登录");
        return ApiResult.ok(cardProductService.create(req, admin));
    }

    /** 编辑套餐：名称/次数/价格/状态（需登录） */
    @PutMapping("/{id}")
    public ApiResult<CardProduct> update(@PathVariable Long id, @RequestBody CardProductReq req,
                                         HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        if (admin == null) return ApiResult.fail("请先登录");
        return ApiResult.ok(cardProductService.update(id, req, admin));
    }

    /** 删除套餐（需登录） */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        if (admin == null) return ApiResult.fail("请先登录");
        cardProductService.delete(id, admin);
        return ApiResult.ok(null);
    }
}
