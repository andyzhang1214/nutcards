-- ============================================================
-- V9 次卡套餐精简 + 优惠券支持赠送次卡
-- 1. card_product 只保留次数/价格/有效期/状态，移除 name/exchange_code
-- 2. coupon 增加 grant_times 字段：>0 表示该券兑换后直接赠送对应次数的次卡
-- ============================================================

ALTER TABLE card_product DROP COLUMN name;
ALTER TABLE card_product DROP COLUMN exchange_code;

ALTER TABLE coupon ADD COLUMN grant_times INT NOT NULL DEFAULT 0;
