-- 开发环境种子数据（H2，由 Hibernate 建表后执行）
-- 演示：有次卡(示例用户A/路亚老王)、无次卡(小李)、一个门店、两张优惠券

INSERT INTO store (id, name, address, phone, hours, status, created_at) VALUES
(1, '示例钓场', '示例地址（请替换为你的门店地址）', '13800000000', '07:00-19:00', 'OPEN', '2026-05-01 08:00:00');

INSERT INTO users (id, openid, nickname, avatar, phone, level, store_id, created_at) VALUES
(1, 'oX001', '示例用户A',     'https://api.dicebear.com/7.x/notionists/svg?seed=demo1', '18900000001', '黄金会员', 1, '2026-06-01 09:00:00'),
(2, 'oX002', '示例用户B',     '',                                                          '18900000002', '普通会员', 1, '2026-07-12 14:30:00'),
(3, 'oX003', '示例用户C', '',                                                          '18900000003', '普通会员', 1, '2026-08-01 11:11:00');

INSERT INTO member_card (user_id, user_name, store_id, name, service, total_times, used_times, remain_times, price, expire_at, status, created_at) VALUES
(1, '示例用户A',     1, '10次卡', '路亚垂钓', 10, 3, 7, 80000, '2026-11-07', 'ACTIVE', '2026-06-01 09:05:00'),
(3, '示例用户C', 1, '3次卡',  '路亚垂钓', 3,  1, 2, 30000, '2026-09-01', 'ACTIVE', '2026-08-01 11:15:00');

INSERT INTO recharge_order (order_no, user_id, user_name, store_id, card_name, times, amount, pay_status, transaction_id, paid_at, created_at) VALUES
('RC202606010900001', 1, '示例用户A',     1, '10次卡', 10, 80000, 'PAID', 'MOCKTXN0001', '2026-06-01 09:05:00', '2026-06-01 09:05:00'),
('RC202608011115002', 3, '示例用户C', 1, '3次卡',  3,  30000, 'PAID', 'MOCKTXN0002', '2026-08-01 11:15:00', '2026-08-01 11:15:00');

INSERT INTO consume_record (user_id, user_name, store_id, service, type, used_times, remain_times, amount, created_at) VALUES
(1, '示例用户A',     1, '路亚垂钓', 'RECHARGE', 0, 10, 80000, '2026-06-01 09:05:00'),
(1, '示例用户A',     1, '路亚垂钓', 'CONSUME',  1, 9,  0,     '2026-06-10 08:00:00'),
(1, '示例用户A',     1, '路亚垂钓', 'CONSUME',  1, 8,  0,     '2026-07-05 10:00:00'),
(1, '示例用户A',     1, '路亚垂钓', 'CONSUME',  1, 7,  0,     '2026-07-20 15:00:00'),
(3, '示例用户C', 1, '路亚垂钓', 'RECHARGE', 0, 3, 30000, '2026-08-01 11:15:00'),
(3, '示例用户C', 1, '路亚垂钓', 'CONSUME',  1, 2, 0,     '2026-08-03 09:00:00');

INSERT INTO coupon (code, user_id, store_id, name, type, threshold, discount_value, status, expire_at, created_at) VALUES
('CPN20260601001', 1, 1, '满200减30',    'FULL_REDUCTION', 20000, 3000, 'AVAILABLE', '2026-12-31', '2026-06-01 09:10:00'),
('CPN20260601002', NULL, 1, '新客9折券', 'DISCOUNT',      0,     90,   'UNCLAIMED', '2026-12-31', '2026-06-01 09:10:00');

INSERT INTO card_product (name, times, price, exchange_code, valid_days, status, created_at, updated_at) VALUES
('5次卡',   5,  40000, 'XC0001', 0, 'ACTIVE', '2026-05-01 08:00:00', '2026-05-01 08:00:00'),
('10次卡',  10, 80000, 'XC0002', 0, 'ACTIVE', '2026-05-01 08:00:00', '2026-05-01 08:00:00'),
('20次卡',  20, 150000, 'XC0003', 0, 'ACTIVE', '2026-05-01 08:00:00', '2026-05-01 08:00:00'),
('30次卡',  30, 210000, 'XC0004', 0, 'ACTIVE', '2026-05-01 08:00:00', '2026-05-01 08:00:00');

INSERT INTO fish_notice (title, content, created_at) VALUES
('本周鱼讯 · 翘嘴爆口', '🔥 本周新场基地翘嘴大开口！\n推荐钓法：傍晚用米诺/波趴搜索水面。\n🎣 昨日有人单场 30+ 尾，个体最大 85cm。\n📅 天气：周六多云 28℃，周日小雨转阴，雨后咬口更凶。', '2026-08-01 09:00:00'),
('本周鱼讯 · 鲈鱼窗口期', '🐟 黑鲈进入清晨窗口期。\n⏰ 建议 6:00-9:00 到场，软虫德州钓组贴底慢拖。\n⚠️ 岸边水草区有挂底风险，记得多备前导。', '2026-07-25 09:00:00'),
('开业公告', '🎉 示例钓场正式开业！\n会员次卡火热发售中，新人 9 折优惠券先到先得。\n🏁 地址：请在后台「门店管理」中填写你的门店地址', '2026-06-01 09:00:00');
