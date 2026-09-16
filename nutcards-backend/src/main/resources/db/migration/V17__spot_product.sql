-- 现场消费物品：管理端维护，小程序现场消费弹层可选择物品，自动带出支付金额
CREATE TABLE IF NOT EXISTS spot_product (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(64) NOT NULL,                       -- 物品名称
    price       INT NOT NULL DEFAULT 0,                     -- 价格（分）
    status      VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',      -- ACTIVE 启用 / DISABLED 停用
    created_at  DATETIME
);

-- 演示数据（可在后台编辑/停用）
INSERT INTO spot_product (name, price, status, created_at) VALUES
('单次垂钓', 3000, 'ACTIVE', NOW()),
('路亚竿租用', 2000, 'ACTIVE', NOW()),
('鱼饵套餐', 1500, 'ACTIVE', NOW());