-- 卡券分享/发送记录（仅后台查看）
CREATE TABLE IF NOT EXISTS share_record (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    type        VARCHAR(8)   NOT NULL,              -- CARD 次卡 / COUPON 优惠券
    target_id   BIGINT       NOT NULL,
    target_name VARCHAR(64),
    channel     VARCHAR(8)   NOT NULL,              -- LINK 复制链接 / IMAGE 生成图片
    share_url   VARCHAR(255),
    image_path  VARCHAR(255),                        -- 生成图片访问路径（IMAGE 时）
    operator    VARCHAR(64),
    created_at  DATETIME
);
CREATE INDEX idx_share_record_created ON share_record (created_at DESC);
