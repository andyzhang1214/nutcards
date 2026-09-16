-- 我的赏金：user_id 改为 phone（手机号），后台录入时填手机号，小程序按登录用户手机号查询
ALTER TABLE user_bounty ADD COLUMN phone VARCHAR(20) AFTER id;

-- 回填：根据 users 表把 user_id 转成手机号
UPDATE user_bounty ub
LEFT JOIN users u ON ub.user_id = u.id
SET ub.phone = u.phone;

-- 删除旧的 user_id 列（其上的索引会随之删除）
ALTER TABLE user_bounty DROP COLUMN user_id;

ALTER TABLE user_bounty ADD INDEX idx_user_bounty_phone (phone);
