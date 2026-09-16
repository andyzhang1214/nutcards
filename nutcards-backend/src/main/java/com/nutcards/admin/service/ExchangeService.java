package com.nutcards.admin.service;

import com.nutcards.admin.dto.CardAdjustReq;
import com.nutcards.admin.entity.Coupon;
import com.nutcards.admin.entity.MemberCard;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.CouponRepository;
import com.nutcards.admin.repository.MemberCardRepository;
import com.nutcards.admin.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * 卡券兑换：输入管理端推送的券码，统一匹配优惠券。
 * - 普通优惠券 → 领取到我的券
 * - 次卡券（type=CARD 或 grantTimes>0）→ 直接给当前用户发卡
 */
@Service
@RequiredArgsConstructor
public class ExchangeService {

    private final CouponRepository couponRepository;
    private final UserRepository userRepository;
    private final CardService cardService;
    private final MemberCardRepository cardRepository;
    private final AuditService auditService;

    @Transactional
    public Map<String, Object> exchange(String code, String openid) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("请输入兑换码");
        }
        String raw = code.trim();
        User user = userRepository.findByOpenid(openid)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在"));

        Coupon coupon = couponRepository.findByCode(raw)
                .orElseThrow(() -> new IllegalArgumentException("兑换码无效"));
        if (!"UNCLAIMED".equals(coupon.getStatus())) {
            throw new IllegalArgumentException("该券已被领取或不可兑换");
        }

        // 次卡券：兑换后直接发卡
        if ("CARD".equals(coupon.getType()) || coupon.getGrantTimes() > 0) {
            int times = Math.max(coupon.getGrantTimes(), 1);
            String cardName = coupon.getName();
            if (cardName == null || cardName.isBlank()) cardName = times + "次卡";

            CardAdjustReq req = new CardAdjustReq();
            req.setOp("add");
            req.setTimes(times);
            req.setAmount(0);
            req.setCardName(cardName);
            req.setService("路亚垂钓");
            if (coupon.getExpireAt() != null) {
                req.setExpireAt(coupon.getExpireAt().toString());
            } else {
                req.setPermanent(true);
            }
            MemberCard card = cardService.adjustCard(user.getId(), req);
            if (coupon.getExpireAt() != null) {
                card.setExpireAt(coupon.getExpireAt());
            }
            cardRepository.save(card);

            coupon.setUserId(user.getId());
            coupon.setStatus("USED");
            couponRepository.save(coupon);

            auditService.record(openid, "EXCHANGE_CARD", "coupon#" + coupon.getId(),
                    cardName + " x" + times + "次");
            Map<String, Object> res = new HashMap<>();
            res.put("type", "CARD");
            res.put("name", cardName);
            res.put("times", times);
            return res;
        }

        // 普通优惠券：领取
        coupon.setUserId(user.getId());
        coupon.setStatus("AVAILABLE");
        couponRepository.save(coupon);
        auditService.record(openid, "EXCHANGE_COUPON", "coupon#" + coupon.getId(), coupon.getName());
        Map<String, Object> res = new HashMap<>();
        res.put("type", "COUPON");
        res.put("name", coupon.getName());
        return res;
    }
}
