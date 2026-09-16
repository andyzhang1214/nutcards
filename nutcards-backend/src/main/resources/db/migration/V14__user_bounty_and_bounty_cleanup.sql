-- 赏金任务：移除图片字段（小程序只展示文字任务列表，不再展示图片）
ALTER TABLE bounty DROP COLUMN image_url;

-- 我的赏金：按用户记录的赏金明细，供「我的赏金」展示与「赏金排行榜」聚合使用
CREATE TABLE IF NOT EXISTS user_bounty (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,                       -- 关联 users.id
    user_name   VARCHAR(64),                           -- 用户昵称/名称（排行榜展示）
    label       VARCHAR(64) NOT NULL,                  -- 赏金标签，如「水果标」「卡券标」
    amount      DECIMAL(12,2) NOT NULL DEFAULT 0,       -- 赏金数值
    created_at  DATETIME,
    INDEX idx_user_bounty_user (user_id)
);
