package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.service.AuditService;
import com.nutcards.admin.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuditService auditService;

    /** 用户列表（分页），支持按昵称模糊搜索、按门店筛选。
     *  includeDeleted=true 时包含已注销用户（默认仅显示正常用户）。 */
    @GetMapping
    public ApiResult<Page<User>> list(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) Long storeId,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size,
                                      @RequestParam(defaultValue = "false") boolean includeDeleted) {
        return ApiResult.ok(userService.list(keyword, storeId, includeDeleted, PageRequest.of(page, size)));
    }

    @GetMapping("/{id}")
    public ApiResult<User> get(@PathVariable Long id) {
        return ApiResult.ok(userService.get(id));
    }

    @GetMapping("/openid/{openid}")
    public ApiResult<User> getByOpenid(@PathVariable String openid) {
        return ApiResult.ok(userService.getByOpenid(openid));
    }

    /** 新增用户 */
    @PostMapping
    public ApiResult<User> create(@RequestBody User user) {
        return ApiResult.ok(userService.create(user));
    }

    /** 注销用户（软删除，仅管理员）：标记 deletedAt，不删关联数据，消费/统计记录完整保留 */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) {
            return ApiResult.fail("仅管理员可删除用户");
        }
        userService.delete(id);
        auditService.record((String) request.getAttribute("authUser"), "USER_SOFT_DELETE", "user#" + id, "注销用户");
        return ApiResult.ok(null);
    }

    /** 恢复已注销用户（仅管理员） */
    @PutMapping("/{id}/restore")
    public ApiResult<Void> restore(@PathVariable Long id, HttpServletRequest request) {
        if (!"ADMIN".equals(request.getAttribute("authRole"))) {
            return ApiResult.fail("仅管理员可操作");
        }
        userService.restore(id);
        auditService.record((String) request.getAttribute("authUser"), "USER_RESTORE", "user#" + id, "恢复用户");
        return ApiResult.ok(null);
    }

    /** 当前登录用户修改自己的昵称/头像（需登录；wx.getUserProfile 已废弃，引导用户主动设置） */
    @PutMapping("/me")
    public ApiResult<User> updateMe(@RequestBody Map<String, String> body, HttpServletRequest request) {
        String uid = (String) request.getAttribute("authUid");
        if (uid == null) return ApiResult.fail("未登录");
        Long userId = Long.parseLong(uid);
        String nickname = body.get("nickname");
        String avatar = body.get("avatar");
        return ApiResult.ok(userService.updateProfile(userId, nickname, avatar));
    }
}
