package com.nutcards.admin.service;

import com.nutcards.admin.entity.Coupon;
import com.nutcards.admin.entity.CouponPolicy;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.CouponPolicyRepository;
import com.nutcards.admin.repository.CouponRepository;
import com.nutcards.admin.repository.UserRepository;
import com.nutcards.admin.util.CacheUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 优惠券发放策略：新注册自动送券 / 一键给全部会员发券。
 */
@Service
@RequiredArgsConstructor
public class CouponPolicyService {

    public static final String KEY_REGISTER = "register_coupon";
    public static final String KEY_BROADCAST = "broadcast_coupon";

    private final CouponPolicyRepository policyRepository;
    private final CouponRepository couponRepository;
    private final UserRepository userRepository;

    private final CacheUtil.ListCache<CouponPolicy> cache = new CacheUtil.ListCache<>();
    private static final String ALL_KEY = "all";

    /** 读取全部策略（后台展示用） */
    public List<CouponPolicy> all() {
        return cache.getOrLoad(ALL_KEY, policyRepository::findAll);
    }

    /** 更新策略 */
    @Transactional
    public CouponPolicy update(String key, CouponPolicy req) {
        CouponPolicy p = policyRepository.findById(key)
                .orElseThrow(() -> new IllegalArgumentException("策略不存在: " + key));
        if (req.getCouponType() != null && !req.getCouponType().isBlank()) {
            if (!"DISCOUNT".equals(req.getCouponType()) && !"CASH".equals(req.getCouponType())
                    && !"FULL_REDUCTION".equals(req.getCouponType())) {
                throw new IllegalArgumentException("券类型仅支持 DISCOUNT / CASH / FULL_REDUCTION");
            }
            p.setCouponType(req.getCouponType());
        }
        if (req.getScope() != null && !req.getScope().isBlank()) {
            if (!"ALL".equals(req.getScope()) && !"RECHARGE".equals(req.getScope()) && !"SPOT".equals(req.getScope())) {
                throw new IllegalArgumentException("使用条件仅支持 ALL / RECHARGE / SPOT");
            }
            p.setScope(req.getScope());
        }
        if (req.getCouponValue() > 0) p.setCouponValue(req.getCouponValue());
        if (req.getThreshold() >= 0) p.setThreshold(req.getThreshold());
        if (req.getValidDays() >= 0) p.setValidDays(req.getValidDays());
        p.setEnabled(req.isEnabled());
        CouponPolicy saved = policyRepository.save(p);

        cache.updateWhere(ALL_KEY, list -> {
            List<CouponPolicy> next = new ArrayList<>(list);
            for (int i = 0; i < next.size(); i++) {
                if (key.equals(next.get(i).getPolicyKey())) {
                    next.set(i, saved);
                    break;
                }
            }
            return next;
        });
        return saved;
    }

    /** 新注册用户自动送券（策略未启用时静默跳过） */
    @Transactional
    public void grantForNewUser(User user) {
        CouponPolicy p = policyRepository.findById(KEY_REGISTER).orElse(null);
        if (p == null || !p.isEnabled()) return;
        couponRepository.save(buildCoupon(p, user));
    }

    /** 一键给全部会员发券，返回发放张数；body 非空时按调用方传入参数（前端输入框当前值）发券，否则用数据库策略 */
    @Transactional
    public int broadcast(Map<String, Object> body) {
        String type;
        int value;
        int threshold = 0;
        int validDays = 0;
        String scope = "ALL";
        if (body != null && body.get("type") != null && !String.valueOf(body.get("type")).isBlank()) {
            type = String.valueOf(body.get("type"));
            value = body.get("discountValue") == null ? 0 : Integer.parseInt(String.valueOf(body.get("discountValue")));
            if (body.get("threshold") != null) threshold = Integer.parseInt(String.valueOf(body.get("threshold")));
            if (body.get("validDays") != null) validDays = Integer.parseInt(String.valueOf(body.get("validDays")));
            if (body.get("scope") != null && !String.valueOf(body.get("scope")).isBlank()) scope = String.valueOf(body.get("scope"));
        } else {
            CouponPolicy p = policyRepository.findById(KEY_BROADCAST).orElse(null);
            if (p == null) {
                throw new IllegalArgumentException("全员发券策略未配置");
            }
            type = p.getCouponType();
            value = p.getCouponValue();
            validDays = p.getValidDays();
        }
        if (!"CASH".equals(type) && !"FULL_REDUCTION".equals(type) && !"DISCOUNT".equals(type)) {
            throw new IllegalArgumentException("卡券发送仅支持立减/满减/折扣券");
        }
        List<User> users = userRepository.findAll();
        int count = 0;
        for (User u : users) {
            if (u == null || u.getId() == null) continue;
            Coupon c = new Coupon();
            c.setCode(genCode());
            c.setStoreId(u.getStoreId());
            c.setName(sendName(type, value, threshold));
            c.setType(type);
            c.setThreshold(threshold);
            c.setDiscountValue(value);
            c.setGrantTimes(0);
            c.setScope(scope);
            c.setUserId(u.getId());
            c.setStatus("AVAILABLE");
            if (validDays > 0) c.setExpireAt(LocalDate.now().plusDays(validDays));
            couponRepository.save(c);
            count++;
        }
        return count;
    }

    private String sendName(String type, int value, int threshold) {
        if ("DISCOUNT".equals(type)) {
            double zhe = value / 10.0;
            return (zhe == Math.floor(zhe) ? ((int) zhe) : zhe) + "折券";
        }
        if ("CASH".equals(type)) return "立减" + (value / 100.0) + "元券";
        return (threshold > 0 ? "满" + (threshold / 100.0) + "元减" + (value / 100.0) + "元券" : "减" + (value / 100.0) + "元券");
    }

    /** 按策略构造一张券：直接绑定到用户（AVAILABLE，登录即可见） */
    private Coupon buildCoupon(CouponPolicy p, User user) {
        Coupon c = new Coupon();
        c.setCode(genCode());
        c.setUserId(user.getId());
        c.setStoreId(user.getStoreId());
        c.setName(policyName(p));
        c.setType(p.getCouponType());
        c.setThreshold(p.getThreshold());
        c.setDiscountValue(p.getCouponValue());
        c.setGrantTimes(0);
        c.setScope(p.getScope() != null && !p.getScope().isBlank() ? p.getScope() : "ALL");
        c.setStatus("AVAILABLE");
        if (p.getValidDays() > 0) {
            c.setExpireAt(LocalDate.now().plusDays(p.getValidDays()));
        }
        return c;
    }

    private String policyName(CouponPolicy p) {
        if ("DISCOUNT".equals(p.getCouponType())) {
            return "新人" + (p.getCouponValue() / 10) + "折券";
        }
        if ("CASH".equals(p.getCouponType())) return "新人立减" + (p.getCouponValue() / 100.0) + "元券";
        int t = p.getThreshold();
        return (t > 0 ? "新人满" + (t / 100.0) + "元减" + (p.getCouponValue() / 100.0) + "元券"
                : "新人减" + (p.getCouponValue() / 100.0) + "元券");
    }

    private String genCode() {
        StringBuilder sb = new StringBuilder("CPN");
        Random r = new Random();
        for (int i = 0; i < 10; i++) sb.append(r.nextInt(10));
        return sb.toString();
    }
}
