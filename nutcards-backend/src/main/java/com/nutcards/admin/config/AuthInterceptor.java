package com.nutcards.admin.config;

import com.nutcards.admin.dto.ApiResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * JWT 鉴权拦截器：除公开接口外，所有 /api/** 必须带 Authorization: Bearer <token>
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    public AuthInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 公开读接口：次卡套餐、鱼讯、赏金任务、排行榜、标签、现场消费物品（小程序无需登录只读）。
        // 同一路径下的写操作（POST/PUT/DELETE）仍需登录并校验角色。
        if ("GET".equals(request.getMethod())
                && (request.getRequestURI().startsWith("/api/card-products")
                    || request.getRequestURI().startsWith("/api/fish-notices")
                    || request.getRequestURI().startsWith("/api/bounties/active")
                    || request.getRequestURI().startsWith("/api/bounties/tasks")
                    || request.getRequestURI().startsWith("/api/user-bounties/leaderboard")
                    || request.getRequestURI().startsWith("/api/bounty-labels")
                    || request.getRequestURI().startsWith("/api/spot-products")
                    || request.getRequestURI().startsWith("/api/stores"))) {
            injectIfValid(request);
            return true;
        }
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return writeUnauthorized(response, "缺少身份令牌");
        }
        String token = auth.substring(7);
        try {
            String subject = jwtUtil.getSubject(token);
            String role = jwtUtil.getClaim(token, "role");
            String uid = jwtUtil.getClaim(token, "uid");
            request.setAttribute("authUser", subject);
            request.setAttribute("authRole", role);
            request.setAttribute("authUid", uid);
            return true;
        } catch (Exception e) {
            return writeUnauthorized(response, "令牌无效或已过期");
        }
    }

    /** 有 token 就校验并注入，无 token 或无效则忽略（用于公开读接口） */
    private void injectIfValid(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) return;
        try {
            String subject = jwtUtil.getSubject(auth.substring(7));
            request.setAttribute("authUser", subject);
        } catch (Exception ignored) {
            // 无效 token 不阻塞公开读接口
        }
    }

    private boolean writeUnauthorized(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"code\":401,\"message\":\"" + msg + "\",\"data\":null}");
        return false;
    }
}
