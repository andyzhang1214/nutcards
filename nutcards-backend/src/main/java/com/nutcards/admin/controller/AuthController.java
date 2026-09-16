package com.nutcards.admin.controller;

import com.nutcards.admin.config.JwtUtil;
import com.nutcards.admin.config.WxService;
import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.dto.ChangePwdReq;
import com.nutcards.admin.dto.LoginReq;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.service.AdminAccountService;
import com.nutcards.admin.service.AuditService;
import com.nutcards.admin.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final JwtUtil jwtUtil;
    private final WxService wxService;
    private final AuditService auditService;
    private final AdminAccountService adminAccountService;

    @Value("${admin.username:admin}")
    private String adminUser;

    /**
     * 小程序登录：wx.login 的 code -> openid -> 自动注册/登录 -> 返回 JWT
     */
    @PostMapping("/wxlogin")
    public ApiResult<Map<String, Object>> wxLogin(@RequestBody LoginReq req) {
        String code = req.getCode();
        if (code == null || code.isBlank()) {
            return ApiResult.fail("缺少 code");
        }
        String openid = wxService.code2Openid(code);
        User user = userService.upsertByOpenid(openid, req.getNickname(), req.getAvatar());

        String token = jwtUtil.generate(openid, Map.of("role", "USER", "uid", String.valueOf(user.getId())));
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("openid", openid);
        data.put("user", user);
        auditService.record(openid, "WX_LOGIN", "user#" + user.getId(), "小程序登录");
        return ApiResult.ok(data);
    }

    /**
     * 管理端登录：账号密码 -> 返回 JWT（role=ADMIN）
     */
    @PostMapping("/admin/login")
    public ApiResult<Map<String, Object>> adminLogin(@RequestBody LoginReq req) {
        if (!adminUser.equals(req.getUsername()) || !adminAccountService.matches(req.getUsername(), req.getPassword())) {
            return ApiResult.fail("账号或密码错误");
        }
        String token = jwtUtil.generate(adminUser, Map.of("role", "ADMIN"));
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("username", adminUser);
        auditService.record(adminUser, "ADMIN_LOGIN", "-", "管理端登录");
        return ApiResult.ok(data);
    }

    /**
     * 管理端二次验证密码（发卡/加次数前使用）。
     * /api/auth/** 不走 JWT 拦截器，这里手动校验 Authorization 中的 ADMIN 令牌，再比对密码。
     */
    /**
     * 绑定手机号：小程序 getPhoneNumber 授权后回传。
     * 真实模式传 code（后端换号）；demo 模式传 phone 直接绑定（仅本地联调）。
     * /api/auth/** 不走拦截器，这里手动校验 Authorization 拿 openid。
     */
    @PostMapping("/bind-phone")
    public ApiResult<User> bindPhone(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return ApiResult.fail("请先登录");
        }
        String openid;
        try {
            openid = jwtUtil.getSubject(auth.substring(7));
        } catch (Exception e) {
            return ApiResult.fail("登录已失效，请重新登录");
        }
        String code = body.get("code");
        String phone = body.get("phone");
        if ((phone == null || phone.isBlank()) && (code == null || code.isBlank())) {
            return ApiResult.fail("缺少手机号");
        }
        String finalPhone = (phone != null && !phone.isBlank())
                ? phone.trim()
                : wxService.getPhoneByCode(code);
        User user = userService.bindPhone(openid, finalPhone);
        auditService.record(openid, "BIND_PHONE", "user#" + user.getId(),
                "绑定手机号 " + maskPhone(finalPhone));
        return ApiResult.ok(user);
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) return phone;
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 管理端二次验证密码（发卡/加次数前使用）。
     * /api/auth/** 不走 JWT 拦截器，这里手动校验 Authorization 中的 ADMIN 令牌，再比对密码。
     */
    @PostMapping("/admin/verify")
    public ApiResult<Void> verifyAdminPwd(@RequestBody LoginReq req, HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return ApiResult.fail("未登录");
        }
        try {
            String role = jwtUtil.getClaim(auth.substring(7), "role");
            if (!"ADMIN".equals(role)) {
                return ApiResult.fail("仅管理员可操作");
            }
        } catch (Exception e) {
            return ApiResult.fail("令牌无效或已过期");
        }
        if (req.getPassword() != null && adminAccountService.matches(adminUser, req.getPassword())) {
            return ApiResult.ok(null);
        }
        return ApiResult.fail("管理员密码错误");
    }

    /**
     * 管理端修改密码：需 ADMIN 令牌 + 旧密码正确，新密码至少 6 位。
     * 首次修改会在 admin_account 表建行持久化，重启不丢失，此后登录/二次验证均按新密码。
     */
    @PostMapping("/admin/change-password")
    public ApiResult<Void> changeAdminPassword(@RequestBody ChangePwdReq req, HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return ApiResult.fail("未登录");
        }
        try {
            String role = jwtUtil.getClaim(auth.substring(7), "role");
            if (!"ADMIN".equals(role)) {
                return ApiResult.fail("仅管理员可操作");
            }
        } catch (Exception e) {
            return ApiResult.fail("令牌无效或已过期");
        }
        if (req.getNewPassword() == null || req.getNewPassword().length() < 6) {
            return ApiResult.fail("新密码至少 6 位");
        }
        if (!req.getNewPassword().equals(req.getConfirmPassword())) {
            return ApiResult.fail("两次输入的新密码不一致");
        }
        if (!adminAccountService.changePassword(adminUser, req.getOldPassword(), req.getNewPassword())) {
            return ApiResult.fail("旧密码错误");
        }
        auditService.record(adminUser, "ADMIN_CHANGE_PWD", "-", "修改管理员密码");
        return ApiResult.ok(null);
    }
}
