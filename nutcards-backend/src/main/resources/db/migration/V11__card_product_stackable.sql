-- 套餐优惠是否允许叠加优惠券：默认 false（与之前行为一致：不叠加），管理员可在套餐表单勾选切换
ALTER TABLE card_product ADD COLUMN stackable BOOLEAN NOT NULL DEFAULT FALSE;