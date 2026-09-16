package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.BountyLabel;
import com.nutcards.admin.service.BountyLabelService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 赏金标签：管理员维护 + 公开只读（小程序我的赏金/排行榜使用） */
@RestController
@RequiredArgsConstructor
public class BountyLabelController {

    private final BountyLabelService service;

    /** 公开：标签字典，供小程序「我的赏金」与排行榜展示 */
    @GetMapping("/api/bounty-labels")
    public ApiResult<List<BountyLabel>> list() {
        return ApiResult.ok(service.listAll());
    }

    @PostMapping("/api/bounty-labels")
    public ApiResult<BountyLabel> create(@RequestBody BountyLabel body, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可创建");
        return ApiResult.ok(service.create(body));
    }

    @PutMapping("/api/bounty-labels/{id}")
    public ApiResult<BountyLabel> rename(@PathVariable Long id, @RequestBody BountyLabel body, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可操作");
        return ApiResult.ok(service.rename(id, body));
    }

    @DeleteMapping("/api/bounty-labels/{id}")
    public ApiResult<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) return ApiResult.fail("仅管理员可操作");
        service.delete(id);
        return ApiResult.ok(null);
    }
}