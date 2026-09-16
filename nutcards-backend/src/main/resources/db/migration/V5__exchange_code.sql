-- ============================================================
-- V5 次卡套餐增加兑换码（管理端推送，用户在小程序「卡券兑换」输入兑换）
-- ============================================================

ALTER TABLE card_product ADD COLUMN exchange_code VARCHAR(64);

UPDATE card_product SET exchange_code = CONCAT('XC', LPAD(id, 4, '0')) WHERE exchange_code IS NULL OR exchange_code = '';
