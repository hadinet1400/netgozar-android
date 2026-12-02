-- =====================================================================
--  NetGozar — install.sql
--  ساخت کامل جدول‌ها و اضافه‌کردن ستون‌های کم‌شده
--
--  نحوهٔ اجرا:
--    ۱) phpMyAdmin را باز کن و دیتابیس خودت را انتخاب کن (سمت چپ).
--    ۲) تب «Import» (یا «وارد کردن») → همین فایل را انتخاب کن → Go.
--    ۳) اگر تب SQL را ترجیح می‌دهی، کل این فایل را داخل آن بچسبان و Execute بزن.
--
--  این فایل «idempotent» است: اجرای دوباره خطا نمی‌دهد و داده‌ها را پاک نمی‌کند.
-- =====================================================================

SET NAMES utf8mb4;
SET @db := DATABASE();

-- ---------------------------------------------------------------------
-- ۱) جدول مدیران
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_admins` (
  `id`         INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `username`   VARCHAR(64)  NOT NULL,
  `pass_hash`  VARCHAR(255) NOT NULL DEFAULT '',
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last_login` DATETIME     NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_ng_admin_user` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۲) کاربران (سریال‌ها)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_users` (
  `id`            INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `bale_user_id`  VARCHAR(64)  NULL,
  `username`      VARCHAR(190) NULL,
  `serial_key`    VARCHAR(64)  NOT NULL,
  `type`          VARCHAR(20)  NOT NULL DEFAULT 'free',
  `status`        VARCHAR(20)  NOT NULL DEFAULT 'active',
  `upload`        BIGINT       NOT NULL DEFAULT 0,
  `download`      BIGINT       NOT NULL DEFAULT 0,
  `total_traffic` BIGINT       NOT NULL DEFAULT 0,
  `balance_bytes` BIGINT       NOT NULL DEFAULT 0,
  `machine_id`    VARCHAR(64)  NULL,
  `device_hint`   VARCHAR(64)  NULL,
  `max_devices`   INT          NOT NULL DEFAULT 0,
  `devices`       TEXT         NULL,
  `phone`         VARCHAR(20)  NULL,
  `email`         VARCHAR(190) NULL,
  `expire_at`     DATETIME     NULL,
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_ng_serial` (`serial_key`),
  KEY `idx_status`  (`status`),
  KEY `idx_created` (`created_at`),
  KEY `idx_bale`    (`bale_user_id`),
  KEY `idx_device_hint` (`device_hint`),
  KEY `idx_phone`   (`phone`),
  KEY `idx_email`   (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۳) سرورها
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_servers` (
  `id`            INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  `name`          VARCHAR(190)  NOT NULL,
  `link`          MEDIUMTEXT    NULL,
  `country`       VARCHAR(8)    NOT NULL DEFAULT 'UN',
  `protocol`      VARCHAR(20)   NOT NULL DEFAULT 'vless',
  `capacity_gb`   DECIMAL(10,2) NOT NULL DEFAULT 0,
  `cost_toman`    INT           NOT NULL DEFAULT 0,
  `provider`      VARCHAR(190)  NOT NULL DEFAULT '',
  `expire_at`     DATETIME      NULL,
  `note`          TEXT          NULL,
  `sort_order`    INT           NOT NULL DEFAULT 0,
  `enabled`       TINYINT(1)    NOT NULL DEFAULT 1,
  `created_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `panel_type`    VARCHAR(20)   NOT NULL DEFAULT 'static',
  `panel_url`     VARCHAR(255)  NOT NULL DEFAULT '',
  `panel_user`    VARCHAR(120)  NOT NULL DEFAULT '',
  `panel_pass`    VARCHAR(255)  NOT NULL DEFAULT '',
  `panel_token`   TEXT          NULL,
  `panel_inbound` VARCHAR(120)  NOT NULL DEFAULT '',
  `panel_flow`    VARCHAR(40)   NOT NULL DEFAULT '',
  `panel_host`    VARCHAR(190)  NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  KEY `idx_enabled_sort` (`enabled`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۴) سهمیهٔ هر کاربر روی هر سرور
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_user_servers` (
  `id`             INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id`        INT UNSIGNED NOT NULL,
  `server_id`      INT UNSIGNED NOT NULL,
  `quota_bytes`    BIGINT       NOT NULL DEFAULT 0,
  `used_bytes`     BIGINT       NOT NULL DEFAULT 0,
  `enabled`        TINYINT(1)   NOT NULL DEFAULT 1,
  `state`          VARCHAR(16)  NOT NULL DEFAULT 'active',
  `panel_client_id` VARCHAR(190) NOT NULL DEFAULT '',
  `link`           MEDIUMTEXT   NULL,
  `expire_at`      DATETIME     NULL,
  `last_sync`      DATETIME     NULL,
  `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_user_server` (`user_id`, `server_id`),
  KEY `idx_server`       (`server_id`),
  KEY `idx_user`         (`user_id`),
  KEY `idx_server_state` (`server_id`, `state`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۵) تنظیمات
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_settings` (
  `id`       INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `key_name` VARCHAR(190) NOT NULL,
  `value`    LONGTEXT     NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_key_name` (`key_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۶) پلن‌ها
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_plans` (
  `id`          INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  `name`        VARCHAR(190)  NOT NULL,
  `traffic_gb`  DECIMAL(10,2) NOT NULL DEFAULT 0,
  `price_toman` INT           NOT NULL DEFAULT 0,
  `days`        INT           NOT NULL DEFAULT 30,
  `sort_order`  INT           NOT NULL DEFAULT 0,
  `enabled`     TINYINT(1)    NOT NULL DEFAULT 1,
  `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_enabled_sort` (`enabled`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۷) سفارش‌ها
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_orders` (
  `id`            INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  `user_id`       INT UNSIGNED  NOT NULL,
  `plan_id`       INT UNSIGNED  NULL,
  `type`          VARCHAR(20)   NOT NULL DEFAULT 'buy',
  `amount_toman`  INT           NOT NULL DEFAULT 0,
  `traffic_gb`    DECIMAL(10,2) NOT NULL DEFAULT 0,
  `days`          INT           NOT NULL DEFAULT 30,
  `status`        VARCHAR(20)   NOT NULL DEFAULT 'pending',
  `receipt_image` TEXT          NULL,
  `receipt_path`  VARCHAR(255)  NULL,
  `receipt_note`  VARCHAR(255)  NULL,
  `site_code`     VARCHAR(16)   NULL,
  `phone`         VARCHAR(20)   NULL,
  `admin_note`    TEXT          NULL,
  `created_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME      NULL,
  PRIMARY KEY (`id`),
  KEY `idx_status_time` (`status`, `created_at`),
  KEY `idx_user`        (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۷.۵) تیکت‌های پشتیبانی و گزارش خطا
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_tickets` (
  `id`          INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id`     INT UNSIGNED NULL,
  `phone`       VARCHAR(20)  NULL,
  `serial_key`  VARCHAR(64)  NULL,
  `machine_id`  VARCHAR(64)  NULL,
  `kind`        VARCHAR(16)  NOT NULL DEFAULT 'support',
  `subject`     VARCHAR(190) NOT NULL DEFAULT '',
  `message`     TEXT         NULL,
  `meta`        TEXT         NULL,
  `replies`     TEXT         NULL,
  `status`      VARCHAR(16)  NOT NULL DEFAULT 'open',
  `unread_user` TINYINT      NOT NULL DEFAULT 0,
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME     NULL,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`),
  KEY `idx_phone` (`phone`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۸) لاگ‌ها
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_logs` (
  `id`         INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id`    INT UNSIGNED NULL,
  `action`     VARCHAR(64)  NOT NULL DEFAULT '',
  `detail`     TEXT         NULL,
  `ip_address` VARCHAR(64)  NOT NULL DEFAULT '',
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_created` (`created_at`),
  KEY `idx_action`  (`action`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۹) تاریخچهٔ ویرایش کاربران
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_user_edits` (
  `id`         INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id`    INT UNSIGNED NOT NULL,
  `action`     VARCHAR(64)  NOT NULL DEFAULT '',
  `detail`     TEXT         NULL,
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۱۰) گزارش مصرف (سرور استاتیک)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_usage_reports` (
  `id`         INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `user_id`    INT UNSIGNED NOT NULL,
  `bytes`      BIGINT       NOT NULL DEFAULT 0,
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۱۱) قوانین مسیریابی
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_rules` (
  `id`         INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `name`       VARCHAR(128) NOT NULL DEFAULT '',
  `rules_json` LONGTEXT     NULL,
  `is_default` TINYINT(1)   NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۱۲) دستگاه‌ها
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_devices` (
  `id`             INT UNSIGNED  NOT NULL AUTO_INCREMENT,
  `install_id`     VARCHAR(64)   NOT NULL,
  `machine_hash`   VARCHAR(190)  NOT NULL DEFAULT '',
  `hostname`       VARCHAR(190)  NOT NULL DEFAULT '',
  `os_user`        VARCHAR(190)  NOT NULL DEFAULT '',
  `app_version`    VARCHAR(32)   NOT NULL DEFAULT '',
  `electron`       VARCHAR(32)   NOT NULL DEFAULT '',
  `chrome`         VARCHAR(32)   NOT NULL DEFAULT '',
  `os_name`        VARCHAR(64)   NOT NULL DEFAULT '',
  `os_release`     VARCHAR(64)   NOT NULL DEFAULT '',
  `os_arch`        VARCHAR(32)   NOT NULL DEFAULT '',
  `cpu_model`      VARCHAR(190)  NOT NULL DEFAULT '',
  `gpu_vendor`     VARCHAR(190)  NOT NULL DEFAULT '',
  `gpu_renderer`   VARCHAR(190)  NOT NULL DEFAULT '',
  `locale`         VARCHAR(32)   NOT NULL DEFAULT '',
  `timezone`       VARCHAR(64)   NOT NULL DEFAULT '',
  `core_version`   VARCHAR(32)   NOT NULL DEFAULT '',
  `serial_key`     VARCHAR(64)   NOT NULL DEFAULT '',
  `active_server`  VARCHAR(190)  NOT NULL DEFAULT '',
  `routing_mode`   VARCHAR(32)   NOT NULL DEFAULT '',
  `cpu_cores`      INT           NOT NULL DEFAULT 0,
  `ram_total`      BIGINT        NOT NULL DEFAULT 0,
  `screen_w`       INT           NOT NULL DEFAULT 0,
  `screen_h`       INT           NOT NULL DEFAULT 0,
  `screen_scale`   DECIMAL(6,3)  NOT NULL DEFAULT 1,
  `server_count`   INT           NOT NULL DEFAULT 0,
  `sub_count`      INT           NOT NULL DEFAULT 0,
  `launch_count`   INT           NOT NULL DEFAULT 0,
  `total_up`       BIGINT        NOT NULL DEFAULT 0,
  `total_down`     BIGINT        NOT NULL DEFAULT 0,
  `total_seconds`  BIGINT        NOT NULL DEFAULT 0,
  `session_count`  INT           NOT NULL DEFAULT 0,
  `connect_count`  INT           NOT NULL DEFAULT 0,
  `portable`       TINYINT(1)    NOT NULL DEFAULT 0,
  `game_mode`      TINYINT(1)    NOT NULL DEFAULT 0,
  `kill_switch`    TINYINT(1)    NOT NULL DEFAULT 0,
  `connected`      TINYINT(1)    NOT NULL DEFAULT 0,
  `packaged`       TINYINT(1)    NOT NULL DEFAULT 1,
  `node_ver`       VARCHAR(32)   NOT NULL DEFAULT '',
  `last_ip`        VARCHAR(64)   NOT NULL DEFAULT '',
  `last_country`   VARCHAR(8)    NOT NULL DEFAULT '',
  `note`           TEXT          NULL,
  `blocked`        TINYINT(1)    NOT NULL DEFAULT 0,
  `first_seen`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last_seen`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uniq_install` (`install_id`),
  KEY `idx_last_seen`  (`last_seen`),
  KEY `idx_version`    (`app_version`),
  KEY `idx_serial`     (`serial_key`),
  KEY `idx_first_seen` (`first_seen`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ---------------------------------------------------------------------
-- ۱۳) نشست‌های دستگاه
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ng_device_sessions` (
  `id`          INT UNSIGNED NOT NULL AUTO_INCREMENT,
  `install_id`  VARCHAR(64)  NOT NULL,
  `server_name` VARCHAR(190) NOT NULL DEFAULT '',
  `duration`    INT          NOT NULL DEFAULT 0,
  `up_bytes`    BIGINT       NOT NULL DEFAULT 0,
  `down_bytes`  BIGINT       NOT NULL DEFAULT 0,
  `unexpected`  TINYINT(1)   NOT NULL DEFAULT 0,
  `ip`          VARCHAR(64)  NOT NULL DEFAULT '',
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_install_time` (`install_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================================
--  بخش دوم: اضافه‌کردن ستون‌های کم‌شده به جدول‌های موجود
--  (برای وقتی که جدول از قبل هست ولی نسخهٔ قدیمی است)
-- =====================================================================

-- ng_servers.panel_type
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='panel_type'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `panel_type` VARCHAR(20) NOT NULL DEFAULT ''static'''
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_servers.panel_url
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='panel_url'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `panel_url` VARCHAR(255) NULL DEFAULT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_servers.panel_user
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='panel_user'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `panel_user` VARCHAR(120) NULL DEFAULT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_servers.panel_pass
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='panel_pass'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `panel_pass` VARCHAR(255) NULL DEFAULT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_servers.panel_token
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='panel_token'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `panel_token` TEXT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_servers.panel_inbound
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='panel_inbound'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `panel_inbound` VARCHAR(120) NULL DEFAULT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_servers.panel_flow
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='panel_flow'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `panel_flow` VARCHAR(40) NULL DEFAULT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_servers.panel_host
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='panel_host'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `panel_host` VARCHAR(190) NULL DEFAULT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_servers.capacity_gb
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_servers' AND column_name='capacity_gb'),
  'DO 0',
  'ALTER TABLE `ng_servers` ADD COLUMN `capacity_gb` DECIMAL(10,2) NOT NULL DEFAULT 0'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_user_servers.panel_client_id
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_user_servers' AND column_name='panel_client_id'),
  'DO 0',
  'ALTER TABLE `ng_user_servers` ADD COLUMN `panel_client_id` VARCHAR(190) NULL DEFAULT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_user_servers.link
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_user_servers' AND column_name='link'),
  'DO 0',
  'ALTER TABLE `ng_user_servers` ADD COLUMN `link` MEDIUMTEXT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_user_servers.state
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_user_servers' AND column_name='state'),
  'DO 0',
  'ALTER TABLE `ng_user_servers` ADD COLUMN `state` VARCHAR(16) NOT NULL DEFAULT ''active'''
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_user_servers.expire_at
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_user_servers' AND column_name='expire_at'),
  'DO 0',
  'ALTER TABLE `ng_user_servers` ADD COLUMN `expire_at` DATETIME NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_user_servers.last_sync
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_user_servers' AND column_name='last_sync'),
  'DO 0',
  'ALTER TABLE `ng_user_servers` ADD COLUMN `last_sync` DATETIME NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_users.balance_bytes
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_users' AND column_name='balance_bytes'),
  'DO 0',
  'ALTER TABLE `ng_users` ADD COLUMN `balance_bytes` BIGINT NOT NULL DEFAULT 0'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_users.max_devices (چند دستگاه روی یک سریال)
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_users' AND column_name='max_devices'),
  'DO 0',
  'ALTER TABLE `ng_users` ADD COLUMN `max_devices` INT NOT NULL DEFAULT 0'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_users.devices (فهرست JSON دستگاه‌های ثبت‌شده)
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_users' AND column_name='devices'),
  'DO 0',
  'ALTER TABLE `ng_users` ADD COLUMN `devices` TEXT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_orders.admin_note
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_orders' AND column_name='admin_note'),
  'DO 0',
  'ALTER TABLE `ng_orders` ADD COLUMN `admin_note` TEXT NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_orders.updated_at
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_orders' AND column_name='updated_at'),
  'DO 0',
  'ALTER TABLE `ng_orders` ADD COLUMN `updated_at` DATETIME NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_orders.receipt_path
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_orders' AND column_name='receipt_path'),
  'DO 0',
  'ALTER TABLE `ng_orders` ADD COLUMN `receipt_path` VARCHAR(255) NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_orders.phone
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_orders' AND column_name='phone'),
  'DO 0',
  'ALTER TABLE `ng_orders` ADD COLUMN `phone` VARCHAR(20) NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_users.phone
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_users' AND column_name='phone'),
  'DO 0',
  'ALTER TABLE `ng_users` ADD COLUMN `phone` VARCHAR(20) NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_users.idx_phone
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=@db AND table_name='ng_users' AND index_name='idx_phone'),
  'DO 0',
  'ALTER TABLE `ng_users` ADD INDEX `idx_phone` (`phone`)'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_orders.site_code
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_orders' AND column_name='site_code'),
  'DO 0',
  'ALTER TABLE `ng_orders` ADD COLUMN `site_code` VARCHAR(16) NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_orders.site_code index
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.statistics WHERE table_schema=@db AND table_name='ng_orders' AND index_name='idx_site_code'),
  'DO 0',
  'ALTER TABLE `ng_orders` ADD INDEX `idx_site_code` (`site_code`)'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_orders.receipt_note
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_orders' AND column_name='receipt_note'),
  'DO 0',
  'ALTER TABLE `ng_orders` ADD COLUMN `receipt_note` VARCHAR(255) NULL'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ng_orders.receipt_image → TEXT (اگر قدیمی VARCHAR است)
SET @sql := IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=@db AND table_name='ng_orders' AND column_name='receipt_image' AND data_type<>'text'),
  'ALTER TABLE `ng_orders` MODIFY COLUMN `receipt_image` TEXT NULL',
  'DO 0'
);
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ---------------------------------------------------------------------
-- تنظیمات پیش‌فرض تست رایگان
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `ng_settings` (`key_name`, `value`) VALUES
  ('trial_traffic_gb',  '1'),
  ('trial_days',        '30'),
  ('trial_auto_assign', '1'),
  ('enforce_quota',     '1'),
  ('free_serial_days',  '30'),
  ('default_traffic_gb','1'),
  ('allow_public_fallback', '0');

-- =====================================================================
--  پایان. اگر بدون خطای قرمز تمام شد، همه‌چیز ساخته شده است.
-- =====================================================================
