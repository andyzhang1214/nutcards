-- 后台按用户查订单（充值/支付记录弹窗）+ 统计按支付状态聚合加速
CREATE INDEX idx_recharge_user_time ON recharge_order(user_id, created_at);
CREATE INDEX idx_recharge_pay_status ON recharge_order(pay_status);
