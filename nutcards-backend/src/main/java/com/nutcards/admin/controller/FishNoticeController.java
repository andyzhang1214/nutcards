package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.dto.FishNoticeReq;
import com.nutcards.admin.entity.FishNotice;
import com.nutcards.admin.service.FishNoticeService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fish-notices")
@RequiredArgsConstructor
public class FishNoticeController {

    private final FishNoticeService fishNoticeService;

    /** 首页 banner 用的最新一条（公开） */
    @GetMapping("/latest")
    public ApiResult<FishNotice> latest() {
        return ApiResult.ok(fishNoticeService.latest());
    }

    /** 历史鱼讯分页（公开，倒序；小程序上滑加载更多） */
    @GetMapping
    public ApiResult<Page<FishNotice>> list(@RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(fishNoticeService.list(page, size));
    }

    /** 管理端推送鱼讯（需管理员登录） */
    @PostMapping
    public ApiResult<FishNotice> create(@RequestBody FishNoticeReq req, HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        String role = (String) request.getAttribute("authRole");
        if (admin == null || !"ADMIN".equals(role)) {
            return ApiResult.fail("仅管理员可推送鱼讯");
        }
        return ApiResult.ok(fishNoticeService.create(req, admin));
    }

    /** 管理端编辑鱼讯 */
    @PutMapping("/{id}")
    public ApiResult<FishNotice> update(@PathVariable Long id, @RequestBody FishNoticeReq req, HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        String role = (String) request.getAttribute("authRole");
        if (admin == null || !"ADMIN".equals(role)) {
            return ApiResult.fail("仅管理员可编辑鱼讯");
        }
        return ApiResult.ok(fishNoticeService.update(id, req, admin));
    }

    /** 管理端删除鱼讯 */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        String admin = (String) request.getAttribute("authUser");
        String role = (String) request.getAttribute("authRole");
        if (admin == null || !"ADMIN".equals(role)) {
            return ApiResult.fail("仅管理员可删除鱼讯");
        }
        fishNoticeService.delete(id, admin);
        return ApiResult.ok(null);
    }
}
