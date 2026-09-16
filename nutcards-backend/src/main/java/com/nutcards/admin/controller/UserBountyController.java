package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.dto.LeaderboardGroup;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.entity.UserBounty;
import com.nutcards.admin.repository.UserRepository;
import com.nutcards.admin.service.UserBountyService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 我的赏金：管理员后台增删改（按手机号）+ 用户端按登录手机号读取 + 公开排行榜（按时间 + 按标签分组） */
@RestController
@RequiredArgsConstructor
public class UserBountyController {

    private final UserBountyService service;
    private final UserRepository userRepository;

    /** 管理员：全部赏金明细（分页） */
    @GetMapping("/api/user-bounties")
    public ApiResult<com.nutcards.admin.dto.PageResult<UserBounty>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可查看");
        return ApiResult.ok(service.listAllPaged(page, size));
    }

    /** 管理员：新增某用户的赏金（phone + label 必填，label 必须来自已建立的赏金标签） */
    @PostMapping("/api/user-bounties")
    public ApiResult<UserBounty> create(@RequestBody UserBounty body, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可操作");
        return ApiResult.ok(service.create(body));
    }

    /** 管理员：修改 */
    @PutMapping("/api/user-bounties/{id}")
    public ApiResult<UserBounty> update(@PathVariable Long id, @RequestBody UserBounty body, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可操作");
        return ApiResult.ok(service.update(id, body));
    }

    /** 管理员：删除 */
    @DeleteMapping("/api/user-bounties/{id}")
    public ApiResult<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可操作");
        service.delete(id);
        return ApiResult.ok(null);
    }

    /** 用户端：读取当前登录用户的赏金（小程序「我的赏金」，按登录用户手机号查询） */
    @GetMapping("/api/user-bounties/me")
    public ApiResult<List<UserBounty>> me(HttpServletRequest request) {
        String uid = (String) request.getAttribute("authUid");
        if (uid == null) return ApiResult.fail("未登录");
        try {
            Long userId = Long.parseLong(uid);
            User user = userRepository.findById(userId).orElse(null);
            if (user == null || user.getPhone() == null || user.getPhone().isBlank()) {
                return ApiResult.ok(List.of()); // 未绑定手机号，视为无赏金
            }
            return ApiResult.ok(service.byPhone(user.getPhone()));
        } catch (NumberFormatException e) {
            return ApiResult.fail("用户标识无效");
        }
    }

    /** 公开：赏金排行榜（period: WEEK/MONTH/YEAR/ALL，默认 ALL=所有标签总和整体排行；label 可选，指定后只统计该标签） */
    @GetMapping("/api/user-bounties/leaderboard")
    public ApiResult<List<LeaderboardGroup>> leaderboard(@RequestParam(defaultValue = "ALL") String period,
                                                         @RequestParam(required = false) String label) {
        return ApiResult.ok(service.leaderboardGrouped(period, label));
    }
}