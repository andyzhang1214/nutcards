package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.ConsumeRecord;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.ConsumeRecordRepository;
import com.nutcards.admin.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/** 消费记录：次卡核销（CONSUME）+ 现场消费（SPOT） */
@RestController
@RequestMapping("/api/consume-records")
@RequiredArgsConstructor
public class ConsumeRecordController {

    private final ConsumeRecordRepository recordRepository;
    private final UserRepository userRepository;

    /** 当前登录用户的消费记录（次卡核销 + 现场消费，排除充值类），按创建时间倒序 */
    @GetMapping("/mine")
    public ApiResult<List<ConsumeRecord>> mine(HttpServletRequest request) {
        String openid = (String) request.getAttribute("authUser");
        if (openid == null) return ApiResult.fail("请先登录");
        User user = userRepository.findByOpenid(openid).orElse(null);
        if (user == null) return ApiResult.ok(List.of());
        List<ConsumeRecord> records = recordRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        records = records.stream()
                .filter(r -> !"RECHARGE".equals(r.getType()))
                .collect(Collectors.toList());
        return ApiResult.ok(records);
    }
}