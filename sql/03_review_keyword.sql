-- ============================================================
-- 评价关键词库（用于提交时的自动审核）
-- 命中任一启用关键词 → 进入「待人工复核」；未命中 → 自动通过
-- 可重复执行
-- ============================================================

CREATE TABLE IF NOT EXISTS `t_review_keyword` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT,
    `word`       VARCHAR(64) NOT NULL COMMENT '关键词',
    `enabled`    TINYINT     NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
    `hit_count`  INT         NOT NULL DEFAULT 0 COMMENT '累计命中次数',
    `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_keyword_word` (`word`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='评价敏感关键词';

-- 兼容旧版本（已建表但缺少 hit_count）
SET @has_hit := (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 't_review_keyword' AND column_name = 'hit_count'
);
SET @sql := IF(@has_hit = 0,
    'ALTER TABLE `t_review_keyword` ADD COLUMN `hit_count` INT NOT NULL DEFAULT 0 COMMENT ''累计命中次数'' AFTER `enabled`',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

INSERT IGNORE INTO `t_review_keyword` (`word`) VALUES
  ('加微信'),
  ('微信号'),
  ('qq群'),
  ('刷单'),
  ('返现'),
  ('私聊'),
  ('假货'),
  ('骗人'),
  ('垃圾'),
  ('违禁');
