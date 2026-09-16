-- V23：用户软删除（deleted_at 标记，不物理删关联数据以避免统计失真）
ALTER TABLE users ADD COLUMN deleted_at DATETIME NULL;
