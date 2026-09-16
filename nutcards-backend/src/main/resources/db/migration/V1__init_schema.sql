-- ============================================================
-- V1 初始化表结构（MySQL 方言；H2 MySQL 兼容模式下亦可运行）
-- 金额单位统一为「分」
-- ============================================================

CREATE TABLE IF NOT EXISTS users (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    openid      VARCHAR(64),
    nickname    VARCHAR(64),
    avatar      VARCHAR(512),
    phone       VARCHAR(32),
    level       VARCHAR(32),
    store_id    BIGINT,
    created_at  DATETIME
);
CREATE UNIQUE INDEX uk_users_openid ON users(openid);

CREATE TABLE IF NOT EXISTS store (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(128),
    address     VARCHAR(256),
    phone       VARCHAR(32),
    hours       VARCHAR(64),
    status      VARCHAR(16),
    created_at  DATETIME
);

CREATE TABLE IF NOT EXISTS member_card (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT,
    user_name   VARCHAR(64),
    store_id    BIGINT,
    name        VARCHAR(64),
    service     VARCHAR(64),
    total_times INT,
    used_times  INT,
    remain_times INT,
    price       INT,
    expire_at   DATE,
    status      VARCHAR(16),
    created_at  DATETIME
);
CREATE INDEX idx_card_user ON member_card(user_id);

CREATE TABLE IF NOT EXISTS recharge_order (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no      VARCHAR(64),
    user_id       BIGINT,
    user_name     VARCHAR(64),
    store_id      BIGINT,
    card_name     VARCHAR(64),
    times         INT,
    amount        INT,
    pay_status    VARCHAR(16),
    transaction_id VARCHAR(64),
    paid_at       DATETIME,
    created_at    DATETIME
);
CREATE UNIQUE INDEX uk_order_no ON recharge_order(order_no);

CREATE TABLE IF NOT EXISTS consume_record (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT,
    user_name   VARCHAR(64),
    store_id    BIGINT,
    service     VARCHAR(64),
    type        VARCHAR(16),
    used_times  INT,
    remain_times INT,
    amount      INT,
    created_at  DATETIME
);
CREATE INDEX idx_record_user ON consume_record(user_id);
CREATE INDEX idx_record_time ON consume_record(created_at);

CREATE TABLE IF NOT EXISTS coupon (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(64),
    user_id     BIGINT,
    store_id    BIGINT,
    name        VARCHAR(128),
    type        VARCHAR(16),
    threshold   INT,
    discount_value INT,
    status      VARCHAR(16),
    expire_at   DATE,
    created_at  DATETIME
);
CREATE UNIQUE INDEX uk_coupon_code ON coupon(code);
CREATE INDEX idx_coupon_user ON coupon(user_id);

CREATE TABLE IF NOT EXISTS audit_log (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(64),
    action      VARCHAR(64),
    target      VARCHAR(128),
    detail      VARCHAR(512),
    created_at  DATETIME
);
CREATE INDEX idx_audit_time ON audit_log(created_at);
