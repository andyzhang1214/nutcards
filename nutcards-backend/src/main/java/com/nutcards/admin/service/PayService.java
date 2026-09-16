package com.nutcards.admin.service;

import com.nutcards.admin.dto.UnifiedOrderReq;
import com.nutcards.admin.entity.CardProduct;
import com.nutcards.admin.entity.ConsumeRecord;
import com.nutcards.admin.entity.Coupon;
import com.nutcards.admin.entity.RechargeOrder;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.CardProductRepository;
import com.nutcards.admin.repository.ConsumeRecordRepository;
import com.nutcards.admin.repository.CouponRepository;
import com.nutcards.admin.repository.RechargeOrderRepository;
import com.nutcards.admin.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 微信支付：统一下单 + 异步通知（幂等）+ 演示环境模拟支付成功。
 */
@Service
@RequiredArgsConstructor
public class PayService {

    private final RechargeOrderRepository orderRepository;
    private final UserRepository userRepository;
    private final CouponRepository couponRepository;
    private final CardProductRepository cardProductRepository;
    private final CardService cardService;
    private final AuditService auditService;
    private final ConsumeRecordRepository recordRepository;

    @Value("${wx.appid:wx_demo_appid}")
    private String appid;
    @Value("${wx.mch-id:}")
    private String mchId;
    @Value("${wx.mch-key:}")
    private String mchKey;
    @Value("${wx.notify-url:}")
    private String notifyUrl;
    @Value("${wx.demo:true}")
    private boolean demo;

    private final RestTemplate rest = new RestTemplate();

    private boolean realPay() {
        return !demo && payConfigured();
    }

    /** 是否已配置真实微信支付参数（商户号 + API 密钥） */
    private boolean payConfigured() {
        return mchId != null && !mchId.isBlank() && mchKey != null && !mchKey.isBlank();
    }

    /** 统一下单：创建 UNPAID 订单，返回 orderNo（演示环境额外返回 demo=true）。支持优惠券直接抵扣 */
    public Map<String, Object> unifiedOrder(UnifiedOrderReq req, String openid) {
        User user = userRepository.findByOpenid(openid)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + openid));
        if (req.getTimes() <= 0 || req.getAmount() <= 0) {
            throw new IllegalArgumentException("次数与金额必须大于 0");
        }

        // 套餐自带优惠（后台配置）：有优惠且套餐不允许叠加时，禁止带优惠券
        int builtinDiscount = 0;
        if (req.getCardProductId() != null) {
            CardProduct prod = cardProductRepository.findById(req.getCardProductId()).orElse(null);
            if (prod != null && prod.getDiscount() > 0) {
                builtinDiscount = prod.getDiscount();
                if (!prod.isStackable()
                    && req.getCouponCode() != null && !req.getCouponCode().isBlank()) {
                    throw new IllegalArgumentException("该套餐已享优惠，不可叠加优惠券");
                }
            }
        }

        // 优惠券抵扣：校验归属/状态/有效期/使用范围，计算优惠金额与实付
        int couponDiscount = 0;
        Long couponId = null;
        String couponName = null;
        if (req.getCouponCode() != null && !req.getCouponCode().isBlank()) {
            Coupon c = couponRepository.findByCode(req.getCouponCode().trim())
                    .orElseThrow(() -> new IllegalArgumentException("优惠券不存在"));
            if (!user.getId().equals(c.getUserId())) {
                throw new IllegalArgumentException("该优惠券不属于当前用户");
            }
            if (!"AVAILABLE".equals(c.getStatus())) {
                throw new IllegalArgumentException("优惠券不可用（可能已使用或失效）");
            }
            if (c.getExpireAt() != null && c.getExpireAt().isBefore(LocalDate.now())) {
                throw new IllegalArgumentException("优惠券已过期");
            }
            if ("SPOT".equals(c.getScope())) {
                throw new IllegalArgumentException("该优惠券仅限普通消费使用");
            }
            if ("CASH".equals(c.getType()) || "FULL_REDUCTION".equals(c.getType())) {
                if (c.getThreshold() > 0 && req.getAmount() < c.getThreshold()) {
                    throw new IllegalArgumentException("未满足满减门槛");
                }
                couponDiscount = Math.min(c.getDiscountValue(), req.getAmount()); // 立减，最高抵到 0
            } else if ("DISCOUNT".equals(c.getType())) {
                int pay = req.getAmount() * c.getDiscountValue() / 100; // 90 = 9折
                couponDiscount = Math.min(req.getAmount() - pay, req.getAmount());
            } else {
                throw new IllegalArgumentException("不支持的优惠券类型: " + c.getType());
            }
            couponId = c.getId();
            couponName = c.getName();
        }
        int discount = builtinDiscount + couponDiscount;
        int payAmount = req.getAmount() - discount;

        RechargeOrder order = new RechargeOrder();
        order.setOrderNo(genOrderNo());
        order.setUserId(user.getId());
        order.setUserName(user.getNickname());
        order.setStoreId(req.getStoreId());
        order.setCardName(req.getCardName() != null ? req.getCardName() : req.getTimes() + "次卡");
        order.setTimes(req.getTimes());
        order.setAmount(req.getAmount());
        order.setCouponId(couponId);
        order.setCouponName(couponName);
        order.setDiscountAmount(discount);
        order.setPayAmount(payAmount);
        order.setPayStatus("UNPAID");
        orderRepository.save(order);

        // 券全额抵扣 → 免单：直接完成支付并发卡、核销优惠券，不调微信
        if (payAmount <= 0) {
            handlePaid(order.getOrderNo(), "FREE_" + order.getOrderNo());
            Map<String, Object> free = new HashMap<>();
            free.put("orderNo", order.getOrderNo());
            free.put("free", true);       // 前端提示「优惠券全额抵扣」
            free.put("discountAmount", discount);
            free.put("payAmount", 0);
            return free;
        }

        // 未配置真实微信支付参数：直接模拟支付成功（落库发卡 + 核销券，业务演示用）
        if (!realPay()) {
            handlePaid(order.getOrderNo(), "SIM_" + order.getOrderNo());
            Map<String, Object> sim = new HashMap<>();
            sim.put("orderNo", order.getOrderNo());
            sim.put("simulated", true);   // 前端提示「支付成功（演示）」
            sim.put("discountAmount", discount);
            sim.put("payAmount", payAmount);
            return sim;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("orderNo", order.getOrderNo());
        result.put("discountAmount", discount);
        result.put("payAmount", payAmount);
        if (realPay()) {
            String prepayId = callWxUnifiedOrder(order, openid);
            result.put("demo", false);
            result.put("payment", buildJsaipPayParams(prepayId));
        } else {
            result.put("demo", true); // 演示：前端模拟支付成功后再回调 /api/pay/simulate
        }
        return result;
    }

    /** 现场消费下单：按金额支付，不发次卡（times=0），支付成功仅记一笔现场消费流水。支持优惠券（仅限普通消费/无限制） */
    public Map<String, Object> spotOrder(int amount, String couponCode, String openid) {
        User user = userRepository.findByOpenid(openid)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + openid));
        if (amount <= 0) {
            throw new IllegalArgumentException("金额必须大于 0");
        }

        // 优惠券抵扣：校验归属/状态/有效期/使用范围
        int discount = 0;
        Long couponId = null;
        String couponName = null;
        if (couponCode != null && !couponCode.isBlank()) {
            Coupon c = couponRepository.findByCode(couponCode.trim())
                    .orElseThrow(() -> new IllegalArgumentException("优惠券不存在"));
            if (!user.getId().equals(c.getUserId())) {
                throw new IllegalArgumentException("该优惠券不属于当前用户");
            }
            if (!"AVAILABLE".equals(c.getStatus())) {
                throw new IllegalArgumentException("优惠券不可用（可能已使用或失效）");
            }
            if (c.getExpireAt() != null && c.getExpireAt().isBefore(LocalDate.now())) {
                throw new IllegalArgumentException("优惠券已过期");
            }
            if ("RECHARGE".equals(c.getScope())) {
                throw new IllegalArgumentException("该优惠券仅限次卡充值使用");
            }
            if ("CASH".equals(c.getType()) || "FULL_REDUCTION".equals(c.getType())) {
                if (c.getThreshold() > 0 && amount < c.getThreshold()) {
                    throw new IllegalArgumentException("未满足满减门槛");
                }
                discount = Math.min(c.getDiscountValue(), amount);
            } else if ("DISCOUNT".equals(c.getType())) {
                int pay = amount * c.getDiscountValue() / 100; // 90 = 9折
                discount = Math.min(amount - pay, amount);
            } else {
                throw new IllegalArgumentException("不支持的优惠券类型: " + c.getType());
            }
            couponId = c.getId();
            couponName = c.getName();
        }
        int payAmount = amount - discount;

        RechargeOrder order = new RechargeOrder();
        order.setOrderNo(genOrderNo());
        order.setUserId(user.getId());
        order.setUserName(user.getNickname());
        order.setStoreId(user.getStoreId());
        order.setCardName("现场消费");
        order.setTimes(0);
        order.setAmount(amount);
        order.setCouponId(couponId);
        order.setCouponName(couponName);
        order.setDiscountAmount(discount);
        order.setPayAmount(payAmount);
        order.setPayStatus("UNPAID");
        orderRepository.save(order);

        // 券全额抵扣 → 免单：直接完成支付并核销优惠券
        if (payAmount <= 0) {
            handlePaid(order.getOrderNo(), "FREE_" + order.getOrderNo());
            Map<String, Object> free = new HashMap<>();
            free.put("orderNo", order.getOrderNo());
            free.put("free", true);
            free.put("discountAmount", discount);
            free.put("payAmount", 0);
            return free;
        }

        // 未配置真实微信支付参数：直接模拟支付成功（落库记账，业务演示用）
        if (!realPay()) {
            handlePaid(order.getOrderNo(), "SIM_" + order.getOrderNo());
            Map<String, Object> sim = new HashMap<>();
            sim.put("orderNo", order.getOrderNo());
            sim.put("simulated", true);   // 前端提示「支付成功（演示）」
            sim.put("discountAmount", discount);
            sim.put("payAmount", payAmount);
            return sim;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("orderNo", order.getOrderNo());
        result.put("discountAmount", discount);
        result.put("payAmount", payAmount);
        if (realPay()) {
            String prepayId = callWxUnifiedOrder(order, openid);
            result.put("demo", false);
            result.put("payment", buildJsaipPayParams(prepayId));
        } else {
            result.put("demo", true);
        }
        return result;
    }

    /** 支付成功处理（幂等）：标记订单 PAID。有次数=次卡充值发卡；无次数=现场消费记账 */
    @Transactional
    public void handlePaid(String orderNo, String transactionId) {
        RechargeOrder order = orderRepository.findByOrderNo(orderNo)
                .orElseThrow(() -> new IllegalArgumentException("订单不存在: " + orderNo));
        if ("PAID".equals(order.getPayStatus())) {
            return; // 已处理，直接返回，保证幂等
        }
        order.setPayStatus("PAID");
        order.setTransactionId(transactionId);
        order.setPaidAt(LocalDateTime.now());
        orderRepository.save(order);

        // 核销优惠券（幂等：PAID 提前 return，券只核销一次）
        if (order.getCouponId() != null) {
            couponRepository.findById(order.getCouponId()).ifPresent(c -> {
                if ("AVAILABLE".equals(c.getStatus())) {
                    c.setStatus("USED");
                    couponRepository.save(c);
                    auditService.record("SYS", "COUPON_USED", "coupon#" + c.getId(),
                            "订单 " + orderNo + " 支付使用优惠券: " + c.getName());
                }
            });
        }

        if (order.getTimes() > 0) {
            cardService.applyRecharge(order);
            auditService.record("SYS", "PAY_PAID", "order#" + orderNo, "支付成功并发卡");
        } else {
            // 现场消费：只记账，不发卡
            ConsumeRecord rec = new ConsumeRecord();
            rec.setUserId(order.getUserId());
            rec.setUserName(order.getUserName());
            rec.setStoreId(order.getStoreId());
            rec.setService("现场消费");
            rec.setType("SPOT");
            rec.setUsedTimes(0);
            rec.setRemainTimes(0);
            rec.setAmount(order.getAmount());
            recordRepository.save(rec);
            auditService.record("SYS", "PAY_PAID", "order#" + orderNo, "现场消费支付成功");
        }
    }

    /** 演示环境：模拟微信异步通知 */
    public void simulatePaid(String orderNo) {
        handlePaid(orderNo, "DEMO_" + orderNo);
    }

    /** 解析微信异步通知 XML，校验签名后调用 handlePaid，返回微信要求的 SUCCESS XML */
    public String handleNotify(String xml) {
        try {
            Map<String, String> map = parseXml(xml);
            String orderNo = map.get("out_trade_no");
            String transactionId = map.get("transaction_id");
            String returnCode = map.get("return_code");
            if (!"SUCCESS".equals(returnCode)) {
                return notifyXml("FAIL", "业务失败");
            }
            if (realPay() && !verifySign(map)) {
                return notifyXml("FAIL", "签名失败");
            }
            handlePaid(orderNo, transactionId);
            return notifyXml("SUCCESS", "OK");
        } catch (Exception e) {
            return notifyXml("FAIL", "处理异常");
        }
    }

    // ---------------- 微信 V2 真实调用 ----------------

    private String callWxUnifiedOrder(RechargeOrder order, String openid) {
        SortedMap<String, String> params = new TreeMap<>();
        params.put("appid", appid);
        params.put("mch_id", mchId);
        params.put("nonce_str", UUID.randomUUID().toString().replace("-", ""));
        params.put("body", order.getCardName());
        params.put("out_trade_no", order.getOrderNo());
        params.put("total_fee", String.valueOf(order.getAmount()));
        params.put("spbill_create_ip", "127.0.0.1");
        params.put("notify_url", notifyUrl);
        params.put("trade_type", "JSAPI");
        params.put("openid", openid);
        params.put("sign", signMd5(params));

        String xml = toXml(params);
        String resp = rest.postForObject("https://api.mch.weixin.qq.com/pay/unifiedorder", xml, String.class);
        Map<String, String> respMap = parseXml(resp);
        if (!"SUCCESS".equals(respMap.get("return_code")) || !"SUCCESS".equals(respMap.get("result_code"))) {
            throw new IllegalStateException("微信统一下单失败: " + respMap.get("return_msg"));
        }
        return respMap.get("prepay_id");
    }

    private Map<String, Object> buildJsaipPayParams(String prepayId) {
        SortedMap<String, String> params = new TreeMap<>();
        params.put("appId", appid);
        params.put("timeStamp", String.valueOf(System.currentTimeMillis() / 1000));
        params.put("nonceStr", UUID.randomUUID().toString().replace("-", ""));
        params.put("package", "prepay_id=" + prepayId);
        params.put("signType", "MD5");
        params.put("sign", signMd5(params));
        Map<String, Object> pay = new HashMap<>(params);
        return pay;
    }

    private String signMd5(SortedMap<String, String> params) {
        StringBuilder sb = new StringBuilder();
        params.forEach((k, v) -> {
            if (v != null && !v.isBlank()) sb.append(k).append("=").append(v).append("&");
        });
        sb.append("key=").append(mchKey);
        return md5Hex(sb.toString()).toUpperCase();
    }

    private boolean verifySign(Map<String, String> map) {
        SortedMap<String, String> params = new TreeMap<>();
        map.forEach((k, v) -> {
            if (!"sign".equals(k) && v != null) params.put(k, v);
        });
        return signMd5(params).equalsIgnoreCase(map.get("sign"));
    }

    private static String md5Hex(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] b = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String toXml(SortedMap<String, String> params) {
        StringBuilder sb = new StringBuilder("<xml>");
        params.forEach((k, v) -> sb.append("<").append(k).append(">").append(v).append("</").append(k).append(">"));
        return sb.append("</xml>").toString();
    }

    private static Map<String, String> parseXml(String xml) {
        Map<String, String> map = new HashMap<>();
        if (xml == null) return map;
        int i = 0;
        while (i < xml.length()) {
            int s = xml.indexOf("<", i);
            if (s < 0) break;
            int e = xml.indexOf(">", s);
            if (e < 0) break;
            String tag = xml.substring(s + 1, e);
            if (tag.startsWith("?") || tag.startsWith("/")) { i = e + 1; continue; }
            int cs = xml.indexOf(">", e);
            int ce = xml.indexOf("</" + tag + ">", cs);
            if (cs < 0 || ce < 0) break;
            map.put(tag, xml.substring(cs + 1, ce));
            i = ce + 1;
        }
        return map;
    }

    private static String notifyXml(String code, String msg) {
        return "<xml><return_code><![CDATA[" + code + "]]></return_code>"
                + "<return_msg><![CDATA[" + msg + "]]></return_msg></xml>";
    }

    private String genOrderNo() {
        return "RC" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + (int) (Math.random() * 9000 + 1000);
    }
}
