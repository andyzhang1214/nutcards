-- 优惠券发放策略增加满减门槛（分），供满减券使用
ALTER TABLE coupon_policy ADD COLUMN threshold INT NOT NULL DEFAULT 0;
