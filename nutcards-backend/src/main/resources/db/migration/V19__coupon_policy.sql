-- 优惠券发放策略：新注册自动送券 / 一键给全部会员发券（后台可配置）
CREATE TABLE IF NOT EXISTS coupon_policy (
    policy_key   VARCHAR(64) PRIMARY KEY,   -- register_coupon / broadcast_coupon
    enabled      TINYINT NOT NULL DEFAULT 0,
    coupon_type  VARCHAR(32),               -- DISCOUNT 折扣券 / CASH 立减券
    coupon_value INT NOT NULL DEFAULT 0,    -- DISCOUNT: 90=9折；CASH: 金额（分）
    valid_days   INT NOT NULL DEFAULT 0,    -- 有效期（天），0=永久
    updated_at   DATETIME
);

INSERT INTO coupon_policy (policy_key, enabled, coupon_type, coupon_value, valid_days, updated_at) VALUES
('register_coupon', 0, 'DISCOUNT', 90, 7, NOW()),
('broadcast_coupon', 0, 'CASH', 500, 30, NOW());
