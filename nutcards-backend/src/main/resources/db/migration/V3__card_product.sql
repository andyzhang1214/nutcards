-- ============================================================
-- V3 次卡套餐表（产品定义）+ 种子
-- 用户在充值面板选择套餐购买，支付成功后按套餐次数发卡
-- ============================================================

CREATE TABLE IF NOT EXISTS card_product (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(64),
    times       INT,
    price       INT,
    status      VARCHAR(16),
    created_at  DATETIME,
    updated_at  DATETIME
);

INSERT INTO card_product (name, times, price, status, created_at, updated_at) VALUES
('5次卡',   5,  40000, 'ACTIVE', '2026-05-01 08:00:00', '2026-05-01 08:00:00'),
('10次卡',  10, 80000, 'ACTIVE', '2026-05-01 08:00:00', '2026-05-01 08:00:00'),
('20次卡',  20, 150000, 'ACTIVE', '2026-05-01 08:00:00', '2026-05-01 08:00:00'),
('30次卡',  30, 210000, 'ACTIVE', '2026-05-01 08:00:00', '2026-05-01 08:00:00');
