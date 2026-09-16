-- 优惠券发放策略增加使用条件（scope）
ALTER TABLE coupon_policy ADD COLUMN scope VARCHAR(32) NOT NULL DEFAULT 'ALL';
