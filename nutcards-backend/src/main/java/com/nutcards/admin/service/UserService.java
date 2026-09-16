package com.nutcards.admin.service;

import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final CouponPolicyService couponPolicyService;

    /** 分页 + 关键词 + 门店筛选；默认排除已注销用户（includeDeleted=true 时包含） */
    public Page<User> list(String keyword, Long storeId, boolean includeDeleted, Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            if (!includeDeleted) {
                preds.add(cb.isNull(root.get("deletedAt")));
            }
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword + "%";
                preds.add(cb.or(
                        cb.like(root.get("nickname"), like),
                        cb.like(root.get("phone"), like)
                ));
            }
            if (storeId != null) {
                preds.add(cb.equal(root.get("storeId"), storeId));
            }
            return cb.and(preds.toArray(new Predicate[0]));
        };
        return userRepository.findAll(spec, pageable);
    }

    public User get(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + id));
    }

    public User getByOpenid(String openid) {
        return userRepository.findByOpenid(openid).orElse(null);
    }

    /** 绑定手机号（用于小程序 getPhoneNumber 授权回传） */
    public User bindPhone(String openid, String phone) {
        User u = userRepository.findByOpenid(openid)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在"));
        u.setPhone(phone);
        return userRepository.save(u);
    }

    /** 小程序登录：按 openid 查找，不存在则新建（默认普通会员）；新用户按策略自动送券。
     *  传入 nickname/avatar 时：新用户直接写入，老用户非空则更新。
     *  已注销的用户重新登录时自动恢复（清空 deletedAt）。 */
    public User upsertByOpenid(String openid, String nickname, String avatar) {
        User u = userRepository.findByOpenid(openid).orElse(null);
        if (u == null) {
            u = new User();
            u.setOpenid(openid);
            u.setLevel("普通会员");
        }
        if (u.getDeletedAt() != null) {
            u.setDeletedAt(null); // 已注销用户重新登录 → 自动恢复
        }
        if (nickname != null && !nickname.isBlank()) {
            u.setNickname(nickname);
        }
        if (avatar != null && !avatar.isBlank()) {
            u.setAvatar(avatar);
        }
        u = userRepository.save(u);
        try {
            couponPolicyService.grantForNewUser(u);
        } catch (Exception ignored) {
            // 送券失败不影响登录
        }
        return u;
    }

    /** 当前登录用户修改昵称/头像；avatar 只允许后端上传路径（/uploads/...）或空 */
    public User updateProfile(Long userId, String nickname, String avatar) {
        User u = get(userId);
        if (nickname != null) {
            String n = nickname.trim();
            if (!n.isEmpty()) u.setNickname(n);
        }
        if (avatar != null) {
            String a = avatar.trim();
            if (!a.isEmpty()) {
                // 拒绝危险 scheme（javascript: / data: / vbscript:），允许 /uploads/ 相对路径或任意 https/http URL
                String lower = a.toLowerCase();
                boolean safe = a.startsWith("/uploads/")
                        || lower.startsWith("https://")
                        || lower.startsWith("http://localhost/");
                if (!safe) throw new IllegalArgumentException("头像地址无效");
                u.setAvatar(a);
            }
        }
        return userRepository.save(u);
    }

    public User upsertByOpenid(String openid) {
        return upsertByOpenid(openid, null, null);
    }

    public User create(User user) {
        if (user.getOpenid() != null && userRepository.existsByOpenid(user.getOpenid())) {
            throw new IllegalArgumentException("openid 已存在");
        }
        if (user.getLevel() == null || user.getLevel().isBlank()) {
            user.setLevel("普通会员");
        }
        return userRepository.save(user);
    }

    /** 注销用户（软删除）：标记 deletedAt，不清理任何关联数据。
     *  消费/充值/统计记录完整保留，管理员可通过 includeDeleted=true 查看已注销用户。 */
    public void delete(Long id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + id));
        if (u.getDeletedAt() != null) {
            throw new IllegalArgumentException("该用户已被注销");
        }
        u.setDeletedAt(LocalDateTime.now());
        userRepository.save(u);
    }

    /** 恢复已注销用户 */
    public void restore(Long id) {
        User u = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("用户不存在: " + id));
        if (u.getDeletedAt() == null) {
            throw new IllegalArgumentException("该用户未被注销，无需恢复");
        }
        u.setDeletedAt(null);
        userRepository.save(u);
    }
}
