package com.nutcards.admin.controller;

import com.nutcards.admin.entity.CardProduct;
import com.nutcards.admin.entity.Coupon;
import com.nutcards.admin.service.CardProductService;
import com.nutcards.admin.service.CouponService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * H5 分享卡片页（公开）：管理后台「分享到微信对话」时把链接发给对方，对方打开即见卡片。
 * 次卡 / 优惠券共用同一模板 share.html。
 */
@Controller
@RequestMapping("/share")
@RequiredArgsConstructor
public class ShareController {

    private final CardProductService cardProductService;
    private final CouponService couponService;

    @GetMapping("/card/{id}")
    public String card(@PathVariable Long id, Model model) {
        CardProduct card = cardProductService.get(id);
        model.addAttribute("type", "次卡");
        model.addAttribute("title", card.getName());
        model.addAttribute("amountText", yuan(card.getPrice()));
        model.addAttribute("subtitle", "路亚垂钓 · 计次消费");
        model.addAttribute("validity", card.getValidDays() > 0
                ? "有效期 " + card.getValidDays() + " 天"
                : "长期有效");
        model.addAttribute("code", "");
        model.addAttribute("useHint", "到店出示本卡核销");
        model.addAttribute("tip", "💡 到店出示本卡即可核销使用；已购买可到小程序「我的-会员卡」查看剩余次数。");
        model.addAttribute("shop", "示例钓场");
        return "share";
    }

    @GetMapping("/coupon/{id}")
    public String coupon(@PathVariable Long id, Model model) {
        Coupon c = couponService.get(id);
        boolean isCard = "CARD".equals(c.getType()) || c.getGrantTimes() > 0;
        model.addAttribute("type", isCard ? "次卡券" : "优惠券");
        model.addAttribute("title", c.getName());
        model.addAttribute("amountText", isCard ? ("赠送 " + Math.max(c.getGrantTimes(), 1) + " 次") : couponDesc(c));
        model.addAttribute("subtitle", isCard ? "到店出示核销使用" : couponSubtitle(c) + scopeText(c));
        model.addAttribute("validity", c.getExpireAt() != null ? "有效期至 " + c.getExpireAt() : "长期有效");
        model.addAttribute("code", c.getCode());
        model.addAttribute("useHint", "凭券码在「我的-卡券兑换」输入兑换");
        model.addAttribute("tip", isCard
                ? "💡 到小程序「我的 → 卡券兑换」，输入上方券码即可领取「" + c.getName() + "」，获得对应次数。"
                : "💡 到小程序「我的 → 卡券兑换」，输入上方券码即可领取，先到先得。");
        model.addAttribute("shop", "示例钓场");
        return "share";
    }

    private String yuan(int fen) {
        return String.format("%.2f", fen / 100.0);
    }

    private String couponSubtitle(Coupon c) {
        if ("DISCOUNT".equals(c.getType())) return "折扣券";
        if ("CASH".equals(c.getType())) return "立减券 · 无门槛";
        return "满减券";
    }

    /** 使用范围文案：无限制不显示 */
    private String scopeText(Coupon c) {
        if ("RECHARGE".equals(c.getScope())) return " · 仅限次卡充值";
        if ("SPOT".equals(c.getScope())) return " · 仅限普通消费";
        return "";
    }

    private String couponDesc(Coupon c) {
        if ("DISCOUNT".equals(c.getType())) {
            double zhe = c.getDiscountValue() / 10.0;
            return zhe == Math.floor(zhe) ? (int) zhe + "折" : zhe + "折";
        }
        if ("CASH".equals(c.getType())) {
            return "立减" + yuan(c.getDiscountValue()) + "元";
        }
        String t = c.getThreshold() > 0 ? "满" + yuan(c.getThreshold()) + "元" : "无门槛";
        return t + "减" + yuan(c.getDiscountValue()) + "元";
    }

    private String maskCode(String code) {
        if (code == null || code.length() <= 4) return code;
        return code.substring(0, code.length() - 4).replaceAll(".", "*") + code.substring(code.length() - 4);
    }
}
