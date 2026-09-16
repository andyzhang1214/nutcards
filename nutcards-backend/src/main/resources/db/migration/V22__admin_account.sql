-- 管理员账号表：后台「修改密码」后密码以 BCrypt 哈希持久化，重启不丢失
-- 首次修改密码时自动建行；未建行前登录/校验仍回退到 application.yml 的 admin.password
CREATE TABLE IF NOT EXISTS admin_account (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL,
    password_hash VARCHAR(128) NOT NULL,
    updated_at    DATETIME
);
CREATE UNIQUE INDEX uk_admin_account_username ON admin_account(username);
