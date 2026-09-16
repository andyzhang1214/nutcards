package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.dto.CardAdjustReq;
import com.nutcards.admin.dto.CardStatusVO;
import com.nutcards.admin.entity.MemberCard;
import com.nutcards.admin.service.CardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    /** 次卡状态，供小程序 banner 显示（按用户 id） */
    @GetMapping("/status/{userId}")
    public ApiResult<CardStatusVO> status(@PathVariable Long userId) {
        return ApiResult.ok(cardService.cardStatus(userId));
    }

    /** 次卡状态，按 openid 查询（小程序前端更方便） */
    @GetMapping("/status/openid/{openid}")
    public ApiResult<CardStatusVO> statusByOpenid(@PathVariable String openid) {
        return ApiResult.ok(cardService.cardStatusByOpenid(openid));
    }

    /** 给用户增加 / 减少次卡：op = add | reduce */
    @PutMapping("/{userId}")
    public ApiResult<MemberCard> adjust(@PathVariable Long userId, @RequestBody CardAdjustReq req) {
        return ApiResult.ok(cardService.adjustCard(userId, req));
    }
}
