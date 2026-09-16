-- 充值订单支持优惠券抵扣：记录使用的券、优惠金额与实付金额
ALTER TABLE recharge_order
    ADD COLUMN coupon_id        BIGINT       NULL,
    ADD COLUMN coupon_name      VARCHAR(64)  NULL,
    ADD COLUMN discount_amount  INT          NOT NULL DEFAULT 0,
    ADD COLUMN pay_amount       INT          NOT NULL DEFAULT 0;
