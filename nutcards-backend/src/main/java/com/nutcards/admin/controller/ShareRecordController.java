package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.ShareRecord;
import com.nutcards.admin.repository.ShareRecordRepository;
import com.nutcards.admin.service.ShareImageService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 卡券分享：生成分享图片（JPG 存本地）+ 发送记录（仅后台查看）。
 * 所有接口需登录，且写操作仅 ADMIN。
 */
@RestController
@RequestMapping("/api/share")
@RequiredArgsConstructor
public class ShareRecordController {

    private final ShareImageService shareImageService;
    private final ShareRecordRepository recordRepository;

    private String operator(HttpServletRequest request) {
        return (String) request.getAttribute("authUser");
    }

    private void requireAdmin(HttpServletRequest request) {
        Object role = request.getAttribute("authRole");
        if (!"ADMIN".equals(role)) {
            throw new IllegalArgumentException("仅管理员可操作");
        }
    }

    /** 生成分享图片（保存到本地 share-images/，写 IMAGE 发送记录） */
    @PostMapping("/generate-image")
    public ApiResult<Map<String, Object>> generateImage(@RequestBody Map<String, Object> body,
                                                        HttpServletRequest request) {
        requireAdmin(request);
        String type = String.valueOf(body.getOrDefault("type", ""));
        Long id = Long.valueOf(String.valueOf(body.get("id")));
        try {
            return ApiResult.ok(shareImageService.generate(type, id, operator(request)));
        } catch (Exception e) {
            return ApiResult.fail("图片生成失败: " + e.getMessage());
        }
    }

    /** 记录“复制链接”分享（写 LINK 发送记录） */
    @PostMapping("/record-link")
    public ApiResult<ShareRecord> recordLink(@RequestBody Map<String, Object> body,
                                             HttpServletRequest request) {
        requireAdmin(request);
        String type = String.valueOf(body.getOrDefault("type", ""));
        Long id = Long.valueOf(String.valueOf(body.get("id")));
        return ApiResult.ok(shareImageService.recordLink(type, id, operator(request)));
    }

    /** 发送记录列表（仅后台，倒序，分页） */
    @GetMapping("/records")
    public ApiResult<org.springframework.data.domain.Page<ShareRecord>> records(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(recordRepository.findAllByOrderByCreatedAtDesc(
                org.springframework.data.domain.PageRequest.of(page, size)));
    }
}
