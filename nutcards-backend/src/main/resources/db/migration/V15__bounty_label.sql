-- 赏金标签：管理员维护的标签词典，供「我的赏金」记录时选择与排行榜按标签分组使用
CREATE TABLE IF NOT EXISTS bounty_label (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(64) NOT NULL,                       -- 标签名称（如「水果标」「卡券标」），唯一
    created_at  DATETIME,
    UNIQUE KEY uk_bounty_label_name (name)
);

-- 把已有 user_bounty 中出现过的标签去重回填
INSERT IGNORE INTO bounty_label (name, created_at)
SELECT DISTINCT label, NOW() FROM user_bounty WHERE label IS NOT NULL AND label <> '';