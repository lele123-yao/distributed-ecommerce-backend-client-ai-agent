-- ============================================================
-- AI 商城 C 端用户商城 - 数据库迁移脚本
-- 适用：已执行过 init.sql 的现有数据库（可重复执行，幂等）
-- 全新环境请直接使用已同步更新的 sql/init.sql
-- 连接账号：mall / mall123456，端口 3307
-- 执行方式：mysql --database=mall_admin -e "source migration_mall_c_end.sql"
-- ============================================================

-- 通用：列不存在时才添加（幂等），显式传入库名，支持跨库（订单分库）调用
DROP PROCEDURE IF EXISTS `mall_admin`.`add_col_if_missing`;
DELIMITER $$
CREATE PROCEDURE `mall_admin`.`add_col_if_missing`(IN db VARCHAR(64), IN tbl VARCHAR(64),
                                                  IN col VARCHAR(64), IN decl VARCHAR(255))
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = db AND TABLE_NAME = tbl AND COLUMN_NAME = col
  ) THEN
    SET @s = CONCAT('ALTER TABLE `', db, '`.`', tbl, '` ADD COLUMN `', col, '` ', decl);
    PREPARE stmt FROM @s;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;
  END IF;
END$$
DELIMITER ;

-- ===================== mall_admin =====================

-- 1. 会员表增加登录密码（BCrypt）
CALL add_col_if_missing('mall_admin', 'member', 'password', "VARCHAR(100) DEFAULT NULL COMMENT 'BCrypt 登录密码'");
-- 演示会员统一初始密码 123456（与 admin 同哈希）
UPDATE `mall_admin`.`member` SET `password` = '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a'
WHERE `password` IS NULL OR `password` = '';

-- 2. 收货地址表
CREATE TABLE IF NOT EXISTS `mall_admin`.`member_address` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '会员ID',
  `receiver` VARCHAR(50) NOT NULL COMMENT '收货人',
  `phone` VARCHAR(20) NOT NULL COMMENT '手机号',
  `province` VARCHAR(50) DEFAULT NULL,
  `city` VARCHAR(50) DEFAULT NULL,
  `district` VARCHAR(50) DEFAULT NULL,
  `detail` VARCHAR(255) NOT NULL COMMENT '详细地址',
  `is_default` TINYINT DEFAULT 0 COMMENT '是否默认 1是 0否',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员收货地址';

-- 3. 购物车表
CREATE TABLE IF NOT EXISTS `mall_admin`.`cart` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT '会员ID',
  `product_id` BIGINT NOT NULL,
  `quantity` INT NOT NULL DEFAULT 1,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_product` (`user_id`, `product_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车';

-- 4. 优惠券增加适用范围
CALL add_col_if_missing('mall_admin', 'coupon', 'target_type', "TINYINT DEFAULT 0 COMMENT '适用范围 0全员 1指定会员'");
CALL add_col_if_missing('mall_admin', 'coupon', 'target_member_ids', "VARCHAR(500) DEFAULT NULL COMMENT '指定会员ID，逗号分隔'");
-- 演示：券3「数码专场9折」指定给会员 1,3,5；券6「零食节8.8折」指定给会员 2,4
UPDATE `mall_admin`.`coupon` SET `target_type` = 1, `target_member_ids` = '1,3,5' WHERE `id` = 3;
UPDATE `mall_admin`.`coupon` SET `target_type` = 1, `target_member_ids` = '2,4' WHERE `id` = 6;

-- 5. 订单模板表增加物流字段
CALL add_col_if_missing('mall_admin', 't_order_template', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_admin', 't_order_template', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");

-- 6. 字典增加「已发货=4」
INSERT INTO `mall_admin`.`dict_item` (`type_code`, `item_label`, `item_value`, `sort`, `status`, `remark`)
SELECT 'order_status', '已发货', '4', 5, 1, NULL
WHERE NOT EXISTS (
  SELECT 1 FROM `mall_admin`.`dict_item` WHERE `type_code` = 'order_status' AND `item_value` = '4'
);

-- 7. 演示：给会员 1（林晚晚）预置一条默认收货地址
INSERT INTO `mall_admin`.`member_address` (`user_id`, `receiver`, `phone`, `province`, `city`, `district`, `detail`, `is_default`)
SELECT 1, '林晚晚', '13800001001', '上海市', '上海市', '浦东新区', '世纪大道 100 号环球金融中心 28 层', 1
WHERE NOT EXISTS (SELECT 1 FROM `mall_admin`.`member_address` WHERE `user_id` = 1);

-- ===================== mall_order_0 / mall_order_1（各 4 张物理表） =====================
CALL add_col_if_missing('mall_order_0', 't_order_0', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_order_0', 't_order_0', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");
CALL add_col_if_missing('mall_order_0', 't_order_1', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_order_0', 't_order_1', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");
CALL add_col_if_missing('mall_order_0', 't_order_2', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_order_0', 't_order_2', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");
CALL add_col_if_missing('mall_order_0', 't_order_3', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_order_0', 't_order_3', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");

CALL add_col_if_missing('mall_order_1', 't_order_0', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_order_1', 't_order_0', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");
CALL add_col_if_missing('mall_order_1', 't_order_1', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_order_1', 't_order_1', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");
CALL add_col_if_missing('mall_order_1', 't_order_2', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_order_1', 't_order_2', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");
CALL add_col_if_missing('mall_order_1', 't_order_3', 'tracking_no', "VARCHAR(64) DEFAULT NULL COMMENT '物流单号'");
CALL add_col_if_missing('mall_order_1', 't_order_3', 'ship_time', "DATETIME DEFAULT NULL COMMENT '发货时间'");

-- 清理临时存储过程
DROP PROCEDURE IF EXISTS `mall_admin`.`add_col_if_missing`;

-- 校验
SELECT 'member.password' AS item, COUNT(*) AS ok FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA='mall_admin' AND TABLE_NAME='member' AND COLUMN_NAME='password'
UNION ALL
SELECT 'member_address', COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='mall_admin' AND TABLE_NAME='member_address'
UNION ALL
SELECT 'cart', COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA='mall_admin' AND TABLE_NAME='cart'
UNION ALL
SELECT 'coupon.target_type', COUNT(*) FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA='mall_admin' AND TABLE_NAME='coupon' AND COLUMN_NAME='target_type'
UNION ALL
SELECT 'order0.t_order_0.tracking_no', COUNT(*) FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA='mall_order_0' AND TABLE_NAME='t_order_0' AND COLUMN_NAME='tracking_no'
UNION ALL
SELECT 'order1.t_order_3.ship_time', COUNT(*) FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA='mall_order_1' AND TABLE_NAME='t_order_3' AND COLUMN_NAME='ship_time';
