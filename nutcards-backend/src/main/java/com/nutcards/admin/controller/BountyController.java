package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.Bounty;
import com.nutcards.admin.service.BountyService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 赏金任务：后台 CRUD + 公开任务列表（小程序以文字列表展示） */
@RestController
@RequiredArgsConstructor
public class BountyController {

    private final BountyService service;

    /** 管理员：全部赏金任务 */
    @GetMapping("/api/bounties")
    public ApiResult<List<Bounty>> list() {
        return ApiResult.ok(service.list());
    }

    /** 公开：赏金任务列表（前端赏金页展示） */
    @GetMapping("/api/bounties/tasks")
    public ApiResult<List<Bounty>> tasks() {
        return ApiResult.ok(service.list());
    }

    @GetMapping("/api/bounties/active")
    public ApiResult<Bounty> active() {
        return ApiResult.ok(service.active());
    }

    @PostMapping("/api/bounties")
    public ApiResult<Bounty> create(@RequestBody Bounty body, HttpServletRequest request) {
        String role = (String) request.getAttribute("authRole");
        if (!"ADMIN".equals(role)) return ApiResult.fail("仅管理员可创建");
        return ApiResult.ok(service.create(body));
    }

    @PutMapping("/api/bounties/{id}")
    public ApiResult<Bounty> update(@PathVariable Long id, @RequestBody Bounty body, HttpServletRequest request) {
        String role = (String) request.getAttribute("authRole");
        if (!"ADMIN".equals(role)) return ApiResult.fail("仅管理员可修改");
        return ApiResult.ok(service.update(id, body));
    }

    @DeleteMapping("/api/bounties/{id}")
    public ApiResult<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        String role = (String) request.getAttribute("authRole");
        if (!"ADMIN".equals(role)) return ApiResult.fail("仅管理员可删除");
        service.delete(id);
        return ApiResult.ok(null);
    }
}