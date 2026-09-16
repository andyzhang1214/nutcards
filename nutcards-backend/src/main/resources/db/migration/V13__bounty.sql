-- 赏金榜（通缉令）：管理员后台配置，前端订单/赏金页展示
CREATE TABLE IF NOT EXISTS bounty (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(128) NOT NULL,    -- 主标题，如「楚楚金目 荣二166ML-2」
    subtitle    VARCHAR(64),              -- 副标题，如「DEAD OR ALIVE」
    reward      VARCHAR(256),              -- 奖励文字，如「凡擒获此鱼者赏金币三万」
    image_url   VARCHAR(256) NOT NULL,    -- 通缉令鱼图片 URL（/bounty-images/xxx.jpg 或外链）
    description TEXT,                       -- 底部描述
    status      VARCHAR(16) NOT NULL,      -- ACTIVE 启用 / DISABLED 停用（全局同时只展示一个 ACTIVE）
    created_at  DATETIME,
    updated_at  DATETIME
);