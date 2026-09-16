-- 次卡套餐：优惠金额（分），0 = 无优惠。默认：充值 10 次优惠 200 分（2元）、20 次优惠 400 分（4元），后台可改。
ALTER TABLE card_product ADD COLUMN discount INT NOT NULL DEFAULT 0;

-- 优惠券使用范围：ALL 无限制 / RECHARGE 仅限次卡充值 / SPOT 仅限普通消费
ALTER TABLE coupon ADD COLUMN scope VARCHAR(16) NOT NULL DEFAULT 'ALL';

-- 默认套餐优惠：10 次减 2 元、20 次减 4 元（只对新列生效，不覆盖其它套餐）
UPDATE card_product SET discount = CASE times WHEN 10 THEN 200 WHEN 20 THEN 400 ELSE discount END;
