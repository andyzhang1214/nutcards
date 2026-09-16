package com.nutcards.admin.service;

import com.nutcards.admin.dto.CardAdjustReq;
import com.nutcards.admin.dto.CardStatusVO;
import com.nutcards.admin.entity.ConsumeRecord;
import com.nutcards.admin.entity.MemberCard;
import com.nutcards.admin.entity.RechargeOrder;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.ConsumeRecordRepository;
import com.nutcards.admin.repository.MemberCardRepository;
import com.nutcards.admin.repository.RechargeOrderRepository;
import com.nutcards.admin.repository.UserRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
public class CardService {

    private final UserRepository userRepository;
    private final MemberCardRepository cardRepository;
    private final RechargeOrderRepository orderRepository;
    private final ConsumeRecordRepository recordRepository;
    private final AuditService auditService;

    private final CacheUtil.ObjectCache<CardStatusVO> cache = new CacheUtil.ObjectCache<>();

    /**
     * 给用户增加 / 减少次卡
     * add：累加或新建 ACTIVE 卡，写入充值订单 + 充值流水
     * reduce：核销扣减 ACTIVE 卡用量，写入核销流水
     */
    @Transactional
    public MemberCard adjustCard(Long userId, CardAdjustReq req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + userId));
        if (req.getTimes() <= 0) {
            throw new IllegalArgumentException("次数必须大于 0");
        }

        if ("add".equals(req.getOp())) {
            MemberCard card = cardRepository.findByUserIdAndStatus(userId, "ACTIVE").orElse(null);
            if (card == null) {
                card = new MemberCard();
                card.setUserId(userId);
                card.setUserName(user.getNickname());
                card.setName(req.getCardName() != null ? req.getCardName() : req.getTimes() + "次卡");
                card.setService(req.getService() != null ? req.getService() : "路亚垂钓");
                card.setUsedTimes(0);
                card.setStatus("ACTIVE");
                card.setExpireAt(Boolean.TRUE.equals(req.getPermanent())
                        ? null
                        : (req.getExpireAt() != null
                                ? LocalDate.parse(req.getExpireAt())
                                : LocalDate.now().plusMonths(6)));
            }
            card.setTotalTimes(card.getTotalTimes() + req.getTimes());
            card.setRemainTimes(card.getTotalTimes() - card.getUsedTimes());
            card.setStoreId(req.getStoreId());
            MemberCard saved = cardRepository.save(card);

            int amount = req.getAmount() != null ? req.getAmount() : 0;
            RechargeOrder order = new RechargeOrder();
            order.setOrderNo(genOrderNo());
            order.setUserId(userId);
            order.setUserName(user.getNickname());
            order.setStoreId(req.getStoreId());
            order.setCardName(card.getName());
            order.setTimes(req.getTimes());
            order.setAmount(amount);
            order.setPayStatus("PAID");
            orderRepository.save(order);

            ConsumeRecord rec = new ConsumeRecord();
            rec.setUserId(userId);
            rec.setUserName(user.getNickname());
            rec.setStoreId(req.getStoreId());
            rec.setService(card.getService());
            rec.setType("RECHARGE");
            rec.setUsedTimes(0);
            rec.setRemainTimes(card.getRemainTimes());
            rec.setAmount(amount);
            recordRepository.save(rec);

            auditService.record("ADMIN", "CARD_ADD", "user#" + userId,
                    "增加次卡 " + req.getTimes() + " 次（" + card.getName() + "）");
            evictStatus(user);
            return saved;

        } else if ("reduce".equals(req.getOp())) {
            MemberCard card = cardRepository.findByUserIdAndStatus(userId, "ACTIVE")
                    .orElseThrow(() -> new IllegalArgumentException("该用户没有可用次卡"));
            if (card.getRemainTimes() < req.getTimes()) {
                throw new IllegalArgumentException("剩余次数不足");
            }
            card.setUsedTimes(card.getUsedTimes() + req.getTimes());
            card.setRemainTimes(card.getTotalTimes() - card.getUsedTimes());
            if (card.getRemainTimes() <= 0) {
                card.setStatus("EXPIRED");
            }
            MemberCard saved = cardRepository.save(card);

            ConsumeRecord rec = new ConsumeRecord();
            rec.setUserId(userId);
            rec.setUserName(user.getNickname());
            rec.setStoreId(card.getStoreId());
            rec.setService(card.getService());
            rec.setType("CONSUME");
            rec.setUsedTimes(req.getTimes());
            rec.setRemainTimes(card.getRemainTimes());
            rec.setAmount(0);
            recordRepository.save(rec);

            auditService.record("ADMIN", "CARD_REDUCE", "user#" + userId,
                    "核销次卡 " + req.getTimes() + " 次（余 " + card.getRemainTimes() + "）");
            evictStatus(user);
            return saved;
        } else {
            throw new IllegalArgumentException("未知操作: " + req.getOp());
        }
    }

    /**
     * 查询用户次卡状态，返回给小程序 banner 显示
     */
    public CardStatusVO cardStatus(Long userId) {
        return cache.getOrLoad("u:" + userId, () -> {
            MemberCard card = cardRepository.findByUserIdAndStatus(userId, "ACTIVE").orElse(null);
            return buildStatusVO(card);
        });
    }

    /** 按 openid 查询次卡状态，供小程序 banner 显示 */
    public CardStatusVO cardStatusByOpenid(String openid) {
        return cache.getOrLoad("o:" + openid, () -> {
            User user = userRepository.findByOpenid(openid).orElse(null);
            if (user == null) return new CardStatusVO();
            MemberCard card = cardRepository.findByUserIdAndStatus(user.getId(), "ACTIVE").orElse(null);
            return buildStatusVO(card);
        });
    }

    /**
     * 支付成功后给会员加次卡（由 PayService 在订单置为 PAID 后调用）。
     * 只累加快/新建 ACTIVE 卡并写充值流水，不会重复生成充值订单。
     */
    @Transactional
    public MemberCard applyRecharge(RechargeOrder order) {
        User user = userRepository.findById(order.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + order.getUserId()));
        MemberCard card = cardRepository.findByUserIdAndStatus(user.getId(), "ACTIVE").orElse(null);
        if (card == null) {
            card = new MemberCard();
            card.setUserId(user.getId());
            card.setUserName(user.getNickname());
            card.setName(order.getCardName() != null ? order.getCardName() : order.getTimes() + "次卡");
            card.setService("路亚垂钓");
            card.setUsedTimes(0);
            card.setStatus("ACTIVE");
            card.setStoreId(order.getStoreId());
            card.setExpireAt(LocalDate.now().plusMonths(6));
        } else {
            card.setStoreId(order.getStoreId());
        }
        card.setTotalTimes(card.getTotalTimes() + order.getTimes());
        card.setRemainTimes(card.getTotalTimes() - card.getUsedTimes());
        MemberCard saved = cardRepository.save(card);

        ConsumeRecord rec = new ConsumeRecord();
        rec.setUserId(user.getId());
        rec.setUserName(user.getNickname());
        rec.setStoreId(order.getStoreId());
        rec.setService(card.getService());
        rec.setType("RECHARGE");
        rec.setUsedTimes(0);
        rec.setRemainTimes(card.getRemainTimes());
        rec.setAmount(order.getPayAmount() > 0 ? order.getPayAmount() : order.getAmount());
        recordRepository.save(rec);
        evictStatus(user);
        return saved;
    }

    /** 次卡变动后清除对应用户的缓存 */
    private void evictStatus(User user) {
        cache.remove("u:" + user.getId());
        if (user.getOpenid() != null) {
            cache.remove("o:" + user.getOpenid());
        }
    }

    private CardStatusVO buildStatusVO(MemberCard card) {
        CardStatusVO vo = new CardStatusVO();
        if (card != null && card.getRemainTimes() > 0) {
            vo.setHasCard(true);
            vo.setCardName(card.getName());
            vo.setRemainTimes(card.getRemainTimes());
            vo.setTotalTimes(card.getTotalTimes());
            vo.setUsedTimes(card.getUsedTimes());
            vo.setService(card.getService());
            vo.setExpireAt(card.getExpireAt() != null
                    ? card.getExpireAt().format(DateTimeFormatter.ISO_LOCAL_DATE) : "");
            vo.setStatus(card.getStatus());
        } else {
            vo.setHasCard(false);
        }
        return vo;
    }

    private String genOrderNo() {
        return "RC" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + (int) (Math.random() * 9000 + 1000);
    }
}
