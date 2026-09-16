package com.nutcards.admin.service;

import com.nutcards.admin.dto.GrantCouponReq;
import com.nutcards.admin.entity.Coupon;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.CouponRepository;
import com.nutcards.admin.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponRepository couponRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    /** 管理员发放优惠券（可领通用券，user_id 为空） */
    public Coupon grant(GrantCouponReq req, String admin) {
        Coupon c = new Coupon();
        c.setCode(genCode());
        c.setStoreId(req.getStoreId());
        c.setName(req.getName());
        c.setType(req.getType());
        c.setThreshold(req.getThreshold() == null ? 0 : req.getThreshold());
        c.setDiscountValue(req.getDiscountValue() == null ? 0 : req.getDiscountValue());
        c.setGrantTimes(req.getGrantTimes() == null ? 0 : req.getGrantTimes());
        c.setScope(req.getScope() != null && !req.getScope().isBlank() ? req.getScope() : "ALL");
        c.setStatus("UNCLAIMED");
        c.setExpireAt(resolveExpireAt(req));
        Coupon saved = couponRepository.save(c);
        auditService.record(admin, "COUPON_GRANT", "coupon#" + saved.getId(), saved.getName());
        return saved;
    }

    /** 有效期：validDays>0 → N 天后；否则 expireAt（yyyy-MM-dd）；都未给 → null 永久不限制 */
    private LocalDate resolveExpireAt(GrantCouponReq req) {
        if (req.getValidDays() != null && req.getValidDays() > 0) {
            return LocalDate.now().plusDays(req.getValidDays());
        }
        if (req.getExpireAt() != null && !req.getExpireAt().isBlank()) {
            return LocalDate.parse(req.getExpireAt());
        }
        return null; // 永久
    }

    /** 我的优惠券 + 可领取的通用券 */
    public Map<String, Object> mine(String openid) {
        User u = userRepository.findByOpenid(openid).orElse(null);
        List<Coupon> mine = u == null ? List.of() : couponRepository.findByUserId(u.getId());
        List<Coupon> claimable = couponRepository.findByStatus("UNCLAIMED");
        Map<String, Object> res = new HashMap<>();
        res.put("mine", mine);
        res.put("claimable", claimable);
        return res;
    }

    /** 用户领取优惠券（次卡券不经过此接口，由 ExchangeService 兑换发卡） */
    @Transactional
    public Coupon claim(String code, String openid) {
        Coupon c = couponRepository.findByCode(code)
                .orElseThrow(() -> new IllegalArgumentException("券码不存在"));
        if (!"UNCLAIMED".equals(c.getStatus())) {
            throw new IllegalArgumentException("该券不可领取");
        }
        if ("CARD".equals(c.getType()) || c.getGrantTimes() > 0) {
            throw new IllegalArgumentException("该券为次卡券，请到「卡券兑换」输入券码兑换");
        }
        User u = userRepository.findByOpenid(openid)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在"));
        c.setUserId(u.getId());
        c.setStatus("AVAILABLE");
        return couponRepository.save(c);
    }

    /** 编辑优惠券：名称/类型/门槛/金额/有效期/赠送次数 */
    @Transactional
    public Coupon update(Long id, GrantCouponReq req, String admin) {
        Coupon c = couponRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("优惠券不存在: " + id));
        if (req.getName() != null && !req.getName().isBlank()) c.setName(req.getName());
        if (req.getType() != null && !req.getType().isBlank()) c.setType(req.getType());
        if (req.getThreshold() != null) c.setThreshold(req.getThreshold());
        if (req.getDiscountValue() != null) c.setDiscountValue(req.getDiscountValue());
        if (req.getGrantTimes() != null) c.setGrantTimes(req.getGrantTimes());
        if (req.getScope() != null && !req.getScope().isBlank()) c.setScope(req.getScope());
        // 有效期：validDays 优先（>0 天 / 0=永久），其次 expireAt
        if (req.getValidDays() != null) {
            c.setExpireAt(req.getValidDays() > 0
                    ? LocalDate.now().plusDays(req.getValidDays())
                    : null);
        } else if (req.getExpireAt() != null && !req.getExpireAt().isBlank()) {
            c.setExpireAt(LocalDate.parse(req.getExpireAt()));
        }
        Coupon saved = couponRepository.save(c);
        auditService.record(admin, "COUPON_EDIT", "coupon#" + saved.getId(), saved.getName());
        return saved;
    }

    /** 管理员删除优惠券 */
    @Transactional
    public void delete(Long id, String admin) {
        Coupon c = couponRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("优惠券不存在: " + id));
        couponRepository.delete(c);
        auditService.record(admin, "COUPON_DELETE", "coupon#" + id, c.getName());
    }

    /** 管理员列表（分页，附带领取人昵称/手机号） */
    public org.springframework.data.domain.Page<Coupon> list(Long storeId, org.springframework.data.domain.Pageable pageable) {
        org.springframework.data.domain.Page<Coupon> page = storeId != null
                ? couponRepository.findByStoreId(storeId, pageable)
                : couponRepository.findAll(pageable);
        page.getContent().forEach(c -> {
            if (c.getUserId() != null) {
                userRepository.findById(c.getUserId()).ifPresent(u -> {
                    c.setClaimUserName(u.getNickname());
                    c.setClaimPhone(u.getPhone());
                });
            }
        });
        return page;
    }

    /** 后台「卡券发送」：直接给指定用户发放一张优惠券（AVAILABLE，到账即用） */
    @Transactional
    public Coupon grantToUser(GrantCouponReq req, String admin) {
        Long userId = req.getUserId();
        if (userId == null) throw new IllegalArgumentException("缺少目标用户");
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + userId));
        if (!"CASH".equals(req.getType()) && !"FULL_REDUCTION".equals(req.getType())
                && !"DISCOUNT".equals(req.getType())) {
            throw new IllegalArgumentException("卡券发送仅支持立减/满减/折扣券");
        }
        Coupon c = new Coupon();
        c.setCode(genCode());
        c.setStoreId(req.getStoreId());
        c.setName(genSendName(req));
        c.setType(req.getType());
        c.setThreshold(req.getThreshold() == null ? 0 : req.getThreshold());
        c.setDiscountValue(req.getDiscountValue() == null ? 0 : req.getDiscountValue());
        c.setGrantTimes(0);
        c.setScope(req.getScope() != null && !req.getScope().isBlank() ? req.getScope() : "ALL");
        c.setUserId(userId);
        c.setStatus("AVAILABLE");
        c.setExpireAt(resolveExpireAt(req));
        Coupon saved = couponRepository.save(c);
        auditService.record(admin, "COUPON_SEND", "user#" + userId + " coupon#" + saved.getId(),
                "卡券发送给 " + (u.getNickname() != null ? u.getNickname() : ("#" + userId)));
        return saved;
    }

    private String genSendName(GrantCouponReq req) {
        int v = req.getDiscountValue() == null ? 0 : req.getDiscountValue();
        if ("DISCOUNT".equals(req.getType())) {
            double zhe = v / 10.0;
            return (zhe == Math.floor(zhe) ? ((int) zhe) : zhe) + "折券";
        }
        if ("CASH".equals(req.getType())) return "立减" + (v / 100.0) + "元券";
        int t = req.getThreshold() == null ? 0 : req.getThreshold();
        return (t > 0 ? "满" + (t / 100.0) + "元减" + (v / 100.0) + "元券" : "减" + (v / 100.0) + "元券");
    }

    /** 单张优惠券（分享页用） */
    public Coupon get(Long id) {
        return couponRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("优惠券不存在: " + id));
    }

    private String genCode() {
        StringBuilder sb = new StringBuilder("CPN");
        Random r = new Random();
        for (int i = 0; i < 10; i++) sb.append(r.nextInt(10));
        return sb.toString();
    }
}
