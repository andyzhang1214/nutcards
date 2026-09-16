package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.SpotProduct;
import com.nutcards.admin.service.SpotProductService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 现场消费物品：公开只读列表 + 管理员增删改 */
@RestController
@RequiredArgsConstructor
public class SpotProductController {

    private final SpotProductService service;

    /** 公开：现场消费物品列表（小程序展示；前端只展示 ACTIVE） */
    @GetMapping("/api/spot-products")
    public ApiResult<List<SpotProduct>> list() {
        return ApiResult.ok(service.listAll());
    }

    @PostMapping("/api/spot-products")
    public ApiResult<SpotProduct> create(@RequestBody SpotProduct body, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可操作");
        return ApiResult.ok(service.create(body));
    }

    @PutMapping("/api/spot-products/{id}")
    public ApiResult<SpotProduct> update(@PathVariable Long id, @RequestBody SpotProduct body, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可操作");
        return ApiResult.ok(service.update(id, body));
    }

    @DeleteMapping("/api/spot-products/{id}")
    public ApiResult<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可操作");
        service.delete(id);
        return ApiResult.ok(null);
    }
}