package com.nutcards.admin.service;

import com.nutcards.admin.entity.AdminAccount;
import com.nutcards.admin.repository.AdminAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 管理员账号服务：
 * - 密码校验优先查 admin_account 表（已改过密码），未建行时回退 application.yml 的 admin.password
 * - 修改密码：旧密码校验通过后写入 BCrypt 哈希，首次修改自动建行，此后不再依赖配置默认值
 */
@Service
@RequiredArgsConstructor
public class AdminAccountService {

    private final AdminAccountRepository adminAccountRepository;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Value("${admin.username:admin}")
    private String adminUser;
    @Value("${admin.password:admin123}")
    private String adminPass;

    /** 校验管理员密码：true=通过 */
    public boolean matches(String username, String rawPassword) {
        if (rawPassword == null) return false;
        Optional<AdminAccount> acc = adminAccountRepository.findByUsername(username);
        if (acc.isPresent()) {
            return encoder.matches(rawPassword, acc.get().getPasswordHash());
        }
        return adminPass.equals(rawPassword);
    }

    /**
     * 修改密码：旧密码校验通过后写入新密码
     * @return true=成功；false=旧密码错误或新密码不合法
     */
    public boolean changePassword(String username, String oldRaw, String newRaw) {
        if (oldRaw == null || newRaw == null || newRaw.length() < 6) return false;
        if (!matches(username, oldRaw)) return false;
        AdminAccount acc = adminAccountRepository.findByUsername(username).orElse(null);
        if (acc == null) {
            acc = new AdminAccount();
            acc.setUsername(username);
        }
        acc.setPasswordHash(encoder.encode(newRaw));
        adminAccountRepository.save(acc);
        return true;
    }
}
