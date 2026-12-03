-- ============================================================
-- AI 商城运营管理后台 - 数据库初始化脚本
-- 说明：本脚本会创建 1 个运营库 + 2 个订单分库，并写入演示数据
-- 适用：MySQL 8.0+
-- 执行方式（需 root 或具备建库建用户权限的账号）：
--   mysql -uroot -p < init.sql
-- ============================================================

CREATE DATABASE IF NOT EXISTS `mall_admin` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS `mall_order_0` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS `mall_order_1` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

-- 创建应用连接账号（与后端 application.yml 中的 mall / mall123456 保持一致）
CREATE USER IF NOT EXISTS 'mall'@'%' IDENTIFIED BY 'mall123456';
GRANT ALL PRIVILEGES ON `mall_admin`.* TO 'mall'@'%';
GRANT ALL PRIVILEGES ON `mall_order_0`.* TO 'mall'@'%';
GRANT ALL PRIVILEGES ON `mall_order_1`.* TO 'mall'@'%';
FLUSH PRIVILEGES;

USE `mall_admin`;

DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` VARCHAR(50) NOT NULL COMMENT '登录账号',
  `password` VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
  `nickname` VARCHAR(50) DEFAULT NULL COMMENT '昵称',
  `avatar` VARCHAR(500) DEFAULT NULL COMMENT '头像地址',
  `role` VARCHAR(20) DEFAULT 'ADMIN' COMMENT '角色',
  `status` TINYINT DEFAULT 1 COMMENT '状态 1启用 0禁用',
  `last_login_ip` VARCHAR(64) DEFAULT NULL COMMENT '最近登录IP',
  `last_login_location` VARCHAR(100) DEFAULT NULL COMMENT 'IP属地',
  `last_login_time` DATETIME DEFAULT NULL COMMENT '最近登录时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除 0未删除 1已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运营后台用户表';

DROP TABLE IF EXISTS `product_category`;
CREATE TABLE `product_category` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父级ID，0为一级分类',
  `name` VARCHAR(50) NOT NULL COMMENT '分类名称',
  `icon` VARCHAR(200) DEFAULT NULL COMMENT '图标',
  `sort` INT DEFAULT 0 COMMENT '排序',
  `status` TINYINT DEFAULT 1 COMMENT '状态 1启用 0禁用',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

DROP TABLE IF EXISTS `brand`;
CREATE TABLE `brand` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(50) NOT NULL COMMENT '品牌名称',
  `logo` VARCHAR(500) DEFAULT NULL COMMENT '品牌LOGO',
  `description` VARCHAR(500) DEFAULT NULL COMMENT '品牌介绍',
  `sort` INT DEFAULT 0,
  `status` TINYINT DEFAULT 1 COMMENT '状态 1启用 0禁用',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品品牌表';

DROP TABLE IF EXISTS `product`;
CREATE TABLE `product` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL COMMENT '商品名称',
  `category_id` BIGINT NOT NULL COMMENT '分类ID',
  `brand_id` BIGINT DEFAULT NULL COMMENT '品牌ID',
  `price` DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '售价',
  `stock` INT NOT NULL DEFAULT 0 COMMENT '库存',
  `sales` INT NOT NULL DEFAULT 0 COMMENT '销量',
  `cover` VARCHAR(500) DEFAULT NULL COMMENT '封面图（MinIO 地址）',
  `description` TEXT COMMENT '商品描述',
  `status` TINYINT DEFAULT 1 COMMENT '状态 1上架 0下架',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` TINYINT DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_category` (`category_id`),
  KEY `idx_brand` (`brand_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

DROP TABLE IF EXISTS `dict_type`;
CREATE TABLE `dict_type` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type_code` VARCHAR(50) NOT NULL COMMENT '字典编码',
  `type_name` VARCHAR(50) NOT NULL COMMENT '字典名称',
  `remark` VARCHAR(200) DEFAULT NULL,
  `status` TINYINT DEFAULT 1,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_type_code` (`type_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字典类型表';

DROP TABLE IF EXISTS `dict_item`;
CREATE TABLE `dict_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `type_code` VARCHAR(50) NOT NULL COMMENT '字典编码',
  `item_label` VARCHAR(50) NOT NULL COMMENT '显示名称',
  `item_value` VARCHAR(50) NOT NULL COMMENT '字典值',
  `sort` INT DEFAULT 0,
  `status` TINYINT DEFAULT 1,
  `remark` VARCHAR(200) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_type_code` (`type_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字典项表';

DROP TABLE IF EXISTS `coupon`;
CREATE TABLE `coupon` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(80) NOT NULL COMMENT '优惠券名称',
  `type` TINYINT NOT NULL DEFAULT 1 COMMENT '类型 1满减券 2折扣券',
  `amount` DECIMAL(10,2) DEFAULT 0.00 COMMENT '满减金额',
  `discount` DECIMAL(4,2) DEFAULT 1.00 COMMENT '折扣率，如0.90',
  `threshold` DECIMAL(10,2) DEFAULT 0.00 COMMENT '使用门槛',
  `total` INT NOT NULL DEFAULT 0 COMMENT '发行总量',
  `received` INT NOT NULL DEFAULT 0 COMMENT '已领取数量',
  `per_limit` INT DEFAULT 1 COMMENT '每人限领',
  `start_time` DATETIME DEFAULT NULL,
  `end_time` DATETIME DEFAULT NULL,
  `status` TINYINT DEFAULT 0 COMMENT '状态 0待上架 1已上架 2已下架',
  `target_type` TINYINT DEFAULT 0 COMMENT '适用范围 0全员可领 1指定会员',
  `target_member_ids` VARCHAR(500) DEFAULT NULL COMMENT '指定会员ID，逗号分隔',
  `remark` VARCHAR(255) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` TINYINT DEFAULT 0,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券表';

DROP TABLE IF EXISTS `user_coupon`;
CREATE TABLE `user_coupon` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `coupon_id` BIGINT NOT NULL,
  `member_id` BIGINT NOT NULL,
  `coupon_name` VARCHAR(80) DEFAULT NULL,
  `amount` DECIMAL(10,2) DEFAULT 0.00,
  `threshold` DECIMAL(10,2) DEFAULT 0.00,
  `status` TINYINT DEFAULT 0 COMMENT '状态 0未使用 1已使用 2已过期',
  `receive_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `use_time` DATETIME DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_coupon` (`coupon_id`),
  KEY `idx_member` (`member_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户领取优惠券记录';

DROP TABLE IF EXISTS `seckill_activity`;
CREATE TABLE `seckill_activity` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `title` VARCHAR(80) NOT NULL COMMENT '活动标题',
  `product_id` BIGINT NOT NULL,
  `product_name` VARCHAR(100) DEFAULT NULL,
  `product_image` VARCHAR(500) DEFAULT NULL,
  `seckill_price` DECIMAL(10,2) NOT NULL COMMENT '秒杀价',
  `original_price` DECIMAL(10,2) DEFAULT 0.00 COMMENT '原价',
  `stock` INT NOT NULL DEFAULT 0 COMMENT '秒杀库存',
  `sold` INT NOT NULL DEFAULT 0 COMMENT '已售数量',
  `limit_per_user` INT DEFAULT 1 COMMENT '每人限购',
  `start_time` DATETIME NOT NULL,
  `end_time` DATETIME NOT NULL,
  `status` TINYINT DEFAULT 0 COMMENT '状态 0待上架 1已上架 2已下架',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` TINYINT DEFAULT 0,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀活动表';

DROP TABLE IF EXISTS `member`;
CREATE TABLE `member` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `username` VARCHAR(50) NOT NULL COMMENT '会员账号',
  `password` VARCHAR(100) DEFAULT NULL COMMENT 'BCrypt 登录密码',
  `nickname` VARCHAR(50) DEFAULT NULL,
  `phone` VARCHAR(20) DEFAULT NULL,
  `avatar` VARCHAR(500) DEFAULT NULL,
  `level` TINYINT DEFAULT 1 COMMENT '会员等级 1普通 2白银 3黄金 4铂金',
  `points` INT DEFAULT 0 COMMENT '积分',
  `status` TINYINT DEFAULT 1 COMMENT '状态 1正常 0禁用',
  `register_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` TINYINT DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员表';

-- 会员收货地址（C 端下单使用）
DROP TABLE IF EXISTS `member_address`;
CREATE TABLE `member_address` (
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

-- 购物车
DROP TABLE IF EXISTS `cart`;
CREATE TABLE `cart` (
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

-- ------------------------- 运营库演示数据 -------------------------
INSERT INTO `sys_user` (`username`, `password`, `nickname`, `avatar`, `role`, `status`) VALUES
('admin', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '超级管理员', NULL, 'ADMIN', 1);

INSERT INTO `product_category` (`id`, `parent_id`, `name`, `icon`, `sort`, `status`) VALUES
(1, 0, '手机数码', 'Iphone', 1, 1),
(2, 0, '电脑办公', 'Monitor', 2, 1),
(3, 0, '家用电器', 'Refrigerator', 3, 1),
(4, 0, '服饰鞋包', 'ShoppingBag', 4, 1),
(5, 0, '美妆个护', 'MagicStick', 5, 1),
(6, 0, '食品生鲜', 'Food', 6, 1),
(7, 0, '运动户外', 'Basketball', 7, 1),
(8, 0, '家居家装', 'House', 8, 1),
(11, 1, '手机通讯', NULL, 1, 1),
(12, 1, '平板手表', NULL, 2, 1),
(13, 1, '影音配件', NULL, 3, 1),
(21, 2, '笔记本', NULL, 1, 1),
(22, 2, '办公外设', NULL, 2, 1),
(31, 3, '大家电', NULL, 1, 1),
(32, 3, '生活电器', NULL, 2, 1),
(41, 4, '运动鞋靴', NULL, 1, 1),
(42, 4, '户外服装', NULL, 2, 1),
(51, 5, '彩妆香氛', NULL, 1, 1),
(52, 5, '护肤精华', NULL, 2, 1),
(61, 6, '休闲零食', NULL, 1, 1);

INSERT INTO `brand` (`id`, `name`, `logo`, `description`, `sort`, `status`) VALUES
(1, 'Apple', NULL, '全球知名科技品牌，专注消费电子与软件服务', 1, 1),
(2, '华为', NULL, '国产高端科技品牌，覆盖手机、平板、智慧屏', 2, 1),
(3, '小米', NULL, '高性价比智能硬件与 IoT 生态品牌', 3, 1),
(4, '联想', NULL, '全球领先的个人电脑与智能设备厂商', 4, 1),
(5, '海尔', NULL, '全球大型家电品牌，白电领域龙头', 5, 1),
(6, '美的', NULL, '智能家电制造企业，空调与小家电优势明显', 6, 1),
(7, '耐克', NULL, '全球运动品牌，跑步与篮球装备领导者', 7, 1),
(8, '李宁', NULL, '中国专业运动品牌，国潮代表', 8, 1),
(9, '三只松鼠', NULL, '互联网休闲零食品牌', 9, 1),
(10, '花西子', NULL, '东方美学彩妆品牌', 10, 1);

INSERT INTO `product` (`id`, `name`, `category_id`, `brand_id`, `price`, `stock`, `sales`, `cover`, `description`, `status`) VALUES
(1, 'Apple iPhone 15 Pro 256G 原色钛金属 5G手机', 11, 1, 8999.00, 320, 1860, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20titanium%20smartphone%20on%20clean%20light%20gray%20background%20studio%20lighting&image_size=square', 'A17 Pro 芯片，钛金属边框，支持 5G 双卡双待。', 1),
(2, '华为 Mate 60 Pro 12+512G 雅川青 5G手机', 11, 2, 6999.00, 210, 1420, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20green%20flagship%20smartphone%20on%20white%20background&image_size=square', '卫星通话，昆仑玻璃，鸿蒙 4.0。', 1),
(3, '小米 14 Ultra 16+1T 黑色 5G手机', 11, 3, 6499.00, 180, 980, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20black%20smartphone%20with%20large%20camera%20module&image_size=square', '徕卡光学四摄，第三代骁龙 8。', 1),
(4, 'Apple MacBook Air 13 M3 16+512G 轻薄笔记本电脑', 21, 1, 9499.00, 96, 520, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20slim%20silver%20laptop%20open%20on%20desk&image_size=square', 'M3 芯片，18 小时续航，轻薄便携。', 1),
(5, '联想 拯救者 Y9000P 游戏本笔记本电脑 i9/4070', 21, 4, 10999.00, 64, 310, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20gaming%20laptop%20with%20rgb%20keyboard&image_size=square', '16 英寸 2.5K 240Hz 电竞屏，满血 4070。', 1),
(6, '华为 MatePad Pro 13.2 英寸平板', 12, 2, 5199.00, 120, 260, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20large%20tablet%20with%20stylus%20on%20gray%20background&image_size=square', '柔性 OLED 屏，星闪连接，轻办公利器。', 1),
(7, 'Apple Watch Series 9 45mm 智能手表', 12, 1, 3199.00, 150, 640, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20smartwatch%20with%20black%20sport%20band&image_size=square', '双指互点，全天候视网膜屏，健康监测。', 1),
(8, '小米 Buds 4 Pro 蓝牙降噪耳机', 13, 3, 999.00, 400, 1580, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20wireless%20earbuds%20with%20charging%20case&image_size=square', '48dB 深度降噪，空间音频。', 1),
(9, '海尔 501L 对开门冰箱 一级能效', 31, 5, 3599.00, 45, 230, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20modern%20silver%20double%20door%20refrigerator&image_size=square', '风冷无霜，干湿分储，智能变频。', 1),
(10, '美的 1.5 匹变频空调 酷省电', 31, 6, 2499.00, 88, 410, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20white%20wall%20mounted%20air%20conditioner&image_size=square', '新一级能效，一键防直吹。', 1),
(11, '戴森 V12 Detect 无线吸尘器', 32, 6, 3790.00, 60, 190, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20cordless%20vacuum%20cleaner&image_size=square', '激光探测，智能感知灰尘。', 1),
(12, '耐克 Air Zoom Pegasus 40 跑鞋', 41, 7, 899.00, 260, 920, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20white%20running%20shoes%20on%20studio%20background&image_size=square', '回弹缓震，日常训练首选。', 1),
(13, '李宁 超轻 21 轻量跑鞋', 41, 8, 469.00, 300, 720, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20lightweight%20running%20shoes%20blue%20colorway&image_size=square', '䨻丝鞋面，轻至 230g。', 1),
(14, '北面 2024 户外冲锋衣 三合一', 42, 7, 1299.00, 140, 260, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20an%20outdoor%20windbreaker%20jacket%20on%20hanger&image_size=square', '防风防水，可拆卸抓绒内胆。', 1),
(15, '花西子 同心锁口红礼盒', 51, 10, 399.00, 220, 830, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20chinese%20style%20lipstick%20gift%20box&image_size=square', '东方雕花，丝绒质地。', 1),
(16, '兰蔻 小黑瓶精华肌底液 100ml', 52, 10, 1080.00, 150, 560, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20black%20serum%20bottle%20cosmetic&image_size=square', '修护维稳，焕亮肌肤。', 1),
(17, '三只松鼠 坚果大礼包 1568g', 61, 9, 129.00, 800, 2360, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20nuts%20gift%20box%20snack%20package&image_size=square', '每日坚果，独立小包装。', 1),
(18, '良品铺子 零食大礼包 30 袋', 61, 9, 99.00, 650, 1780, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20colorful%20snack%20packages&image_size=square', '30 袋混合零食，办公室下午茶。', 1),
(19, '迪卡侬 加厚防滑瑜伽垫', 7, 8, 89.00, 500, 410, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20rolled%20purple%20yoga%20mat&image_size=square', 'TPE 环保材质，防滑耐磨。', 1),
(20, '公牛 智能 WiFi 插座 计量版', 8, 3, 79.00, 900, 620, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20white%20smart%20wifi%20plug&image_size=square', '远程控制，电量统计，定时开关。', 1),
(21, '小米 Redmi K70 Pro 16+512G 墨羽 5G手机', 11, 3, 2999.00, 500, 1200, 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20black%20flagship%20smartphone%20on%20clean%20white%20background%20studio%20lighting&image_size=square', '第二代骁龙8旗舰芯，2K 中国屏，120W 神仙秒充，性价比之王。', 1);

INSERT INTO `dict_type` (`type_code`, `type_name`, `remark`, `status`) VALUES
('goods_status', '商品状态', '商品上下架状态', 1),
('order_status', '订单状态', '订单流转状态', 1),
('member_level', '会员等级', '会员成长体系', 1),
('coupon_type', '优惠券类型', '满减/折扣', 1),
('pay_type', '支付方式', '订单支付渠道', 1);

INSERT INTO `dict_item` (`type_code`, `item_label`, `item_value`, `sort`, `status`, `remark`) VALUES
('goods_status', '已上架', '1', 1, 1, NULL),
('goods_status', '已下架', '0', 2, 1, NULL),
('order_status', '待支付', '0', 1, 1, '下单后 15 分钟未支付自动关闭'),
('order_status', '已支付', '1', 2, 1, NULL),
('order_status', '已关闭', '2', 3, 1, NULL),
('order_status', '已完成', '3', 4, 1, NULL),
('order_status', '已发货', '4', 5, 1, NULL),
('member_level', '普通会员', '1', 1, 1, NULL),
('member_level', '白银会员', '2', 2, 1, NULL),
('member_level', '黄金会员', '3', 3, 1, NULL),
('member_level', '铂金会员', '4', 4, 1, NULL),
('coupon_type', '满减券', '1', 1, 1, NULL),
('coupon_type', '折扣券', '2', 2, 1, NULL),
('pay_type', '微信支付', 'wxpay', 1, 1, NULL),
('pay_type', '支付宝', 'alipay', 2, 1, NULL),
('pay_type', '余额支付', 'balance', 3, 1, NULL);

INSERT INTO `coupon` (`id`, `name`, `type`, `amount`, `discount`, `threshold`, `total`, `received`, `per_limit`, `start_time`, `end_time`, `status`, `target_type`, `target_member_ids`, `remark`) VALUES
(1, '新人专享 100 元券', 1, 100.00, 1.00, 299.00, 1000, 268, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 1, 0, NULL, '仅限新用户首单使用'),
(2, '全场满 999 减 150', 1, 150.00, 1.00, 999.00, 500, 190, 2, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_ADD(NOW(), INTERVAL 15 DAY), 1, 0, NULL, '全场通用'),
(3, '数码专场 9 折券', 2, 0.00, 0.90, 500.00, 300, 88, 1, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 10 DAY), 1, 1, '1,3,5', '会员专享：限手机数码分类使用'),
(4, '618 预热 50 元券', 1, 50.00, 1.00, 199.00, 2000, 0, 3, DATE_ADD(NOW(), INTERVAL 10 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY), 0, 0, NULL, '活动未开始'),
(5, '暑期家电 200 元券', 1, 200.00, 1.00, 1999.00, 200, 45, 1, DATE_SUB(NOW(), INTERVAL 20 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), 2, 0, NULL, '已过期下架'),
(6, '零食节 8.8 折券', 2, 0.00, 0.88, 99.00, 800, 312, 2, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 5 DAY), 1, 1, '2,4', '会员专享：食品生鲜分类可用');

INSERT INTO `user_coupon` (`coupon_id`, `member_id`, `coupon_name`, `amount`, `threshold`, `status`, `receive_time`, `use_time`) VALUES
(1, 1, '新人专享 100 元券', 100.00, 299.00, 1, DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)),
(1, 2, '新人专享 100 元券', 100.00, 299.00, 0, DATE_SUB(NOW(), INTERVAL 4 DAY), NULL),
(2, 3, '全场满 999 减 150', 150.00, 999.00, 0, DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
(3, 4, '数码专场 9 折券', 0.00, 500.00, 0, DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
(6, 5, '零食节 8.8 折券', 0.00, 99.00, 1, DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY));

INSERT INTO `seckill_activity` (`id`, `title`, `product_id`, `product_name`, `product_image`, `seckill_price`, `original_price`, `stock`, `sold`, `limit_per_user`, `start_time`, `end_time`, `status`) VALUES
(1, 'Apple Watch S9 限时秒杀', 7, 'Apple Watch Series 9 45mm', 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20smartwatch%20with%20black%20sport%20band&image_size=square', 2299.00, 3199.00, 100, 37, 1, DATE_SUB(NOW(), INTERVAL 2 HOUR), DATE_ADD(NOW(), INTERVAL 5 DAY), 1),
(2, '小米 Buds 4 Pro 秒杀', 8, '小米 Buds 4 Pro 降噪耳机', 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20wireless%20earbuds%20with%20charging%20case&image_size=square', 699.00, 999.00, 200, 128, 2, DATE_SUB(NOW(), INTERVAL 1 HOUR), DATE_ADD(NOW(), INTERVAL 3 DAY), 1),
(3, '耐克 Pegasus 40 秒杀', 12, '耐克 Air Zoom Pegasus 40 跑鞋', 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20white%20running%20shoes%20on%20studio%20background&image_size=square', 599.00, 899.00, 80, 52, 1, DATE_SUB(NOW(), INTERVAL 30 MINUTE), DATE_ADD(NOW(), INTERVAL 2 DAY), 1),
(4, '坚果礼包秒杀（待开始）', 17, '三只松鼠 坚果大礼包 1568g', 'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?prompt=professional%20product%20photo%20of%20a%20nuts%20gift%20box%20snack%20package&image_size=square', 79.00, 129.00, 500, 0, 5, DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 3 DAY), 0);

INSERT INTO `member` (`id`, `username`, `password`, `nickname`, `phone`, `level`, `points`, `status`, `register_time`) VALUES
(1, 'm1001', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '林晚晚', '13800001001', 3, 3280, 1, DATE_SUB(NOW(), INTERVAL 180 DAY)),
(2, 'm1002', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '陈屿', '13800001002', 2, 1560, 1, DATE_SUB(NOW(), INTERVAL 120 DAY)),
(3, 'm1003', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '苏念', '13800001003', 4, 8620, 1, DATE_SUB(NOW(), INTERVAL 300 DAY)),
(4, 'm1004', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '周予安', '13800001004', 1, 320, 1, DATE_SUB(NOW(), INTERVAL 20 DAY)),
(5, 'm1005', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '顾星辞', '13800001005', 3, 4210, 1, DATE_SUB(NOW(), INTERVAL 210 DAY)),
(6, 'm1006', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '江疏影', '13800001006', 2, 980, 1, DATE_SUB(NOW(), INTERVAL 90 DAY)),
(7, 'm1007', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '沈知意', '13800001007', 1, 260, 1, DATE_SUB(NOW(), INTERVAL 15 DAY)),
(8, 'm1008', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '许砚秋', '13800001008', 4, 12050, 1, DATE_SUB(NOW(), INTERVAL 400 DAY)),
(9, 'm1009', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '温以凡', '13800001009', 2, 1780, 1, DATE_SUB(NOW(), INTERVAL 60 DAY)),
(10, 'm1010', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '陆知行', '13800001010', 1, 450, 0, DATE_SUB(NOW(), INTERVAL 10 DAY)),
(11, 'm1011', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '南初', '13800001011', 3, 3890, 1, DATE_SUB(NOW(), INTERVAL 150 DAY)),
(12, 'm1012', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '裴景', '13800001012', 2, 2100, 1, DATE_SUB(NOW(), INTERVAL 75 DAY)),
(13, 'm1013', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '宋清欢', '13800001013', 1, 120, 1, DATE_SUB(NOW(), INTERVAL 5 DAY)),
(14, 'm1014', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '唐砚', '13800001014', 3, 5100, 1, DATE_SUB(NOW(), INTERVAL 240 DAY)),
(15, 'm1015', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '夏之言', '13800001015', 2, 1450, 1, DATE_SUB(NOW(), INTERVAL 45 DAY)),
(16, 'm1016', '$2b$10$7Rmtw.RVeGu8thJDWLwEpeHZOg1LEUJ/Pek9uwu5xIfgG008Qvk/a', '叶楷', '13800001016', 1, 80, 1, DATE_SUB(NOW(), INTERVAL 2 DAY));

INSERT INTO `member_address` (`user_id`, `receiver`, `phone`, `province`, `city`, `district`, `detail`, `is_default`) VALUES
(1, '林晚晚', '13800001001', '上海市', '上海市', '浦东新区', '世纪大道 100 号环球金融中心 28 层', 1),
(2, '陈屿', '13800001002', '广东省', '深圳市', '南山区', '科技园南路 8 号腾讯大厦 12 层', 1);

-- ------------------------- 订单分库分表 DDL -------------------------
-- 分片规则：db = user_id % 2；table = (user_id % 8) DIV 2
-- 这里在运营库保留一份结构模板，两个订单库通过 LIKE 复制出 8 张物理表
USE `mall_admin`;
DROP TABLE IF EXISTS `t_order_template`;
CREATE TABLE `t_order_template` (
  `id` BIGINT NOT NULL COMMENT '主键（雪花ID）',
  `order_no` VARCHAR(32) NOT NULL COMMENT '订单号',
  `user_id` BIGINT NOT NULL COMMENT '下单用户ID（分片键）',
  `member_nickname` VARCHAR(50) DEFAULT NULL COMMENT '会员昵称快照',
  `product_id` BIGINT DEFAULT NULL,
  `product_name` VARCHAR(100) DEFAULT NULL COMMENT '商品名称快照',
  `product_image` VARCHAR(500) DEFAULT NULL,
  `quantity` INT DEFAULT 1 COMMENT '购买数量',
  `unit_price` DECIMAL(10,2) DEFAULT 0.00 COMMENT '商品单价',
  `total_amount` DECIMAL(10,2) DEFAULT 0.00 COMMENT '订单总额',
  `discount_amount` DECIMAL(10,2) DEFAULT 0.00 COMMENT '优惠金额',
  `pay_amount` DECIMAL(10,2) DEFAULT 0.00 COMMENT '实付金额',
  `coupon_id` BIGINT DEFAULT NULL COMMENT '使用的优惠券',
  `status` TINYINT DEFAULT 0 COMMENT '0待支付 1已支付 2已关闭 3已完成 4已发货',
  `order_type` TINYINT DEFAULT 1 COMMENT '1普通订单 2秒杀订单',
  `receiver` VARCHAR(50) DEFAULT NULL,
  `phone` VARCHAR(20) DEFAULT NULL,
  `address` VARCHAR(255) DEFAULT NULL,
  `remark` VARCHAR(255) DEFAULT NULL,
  `tracking_no` VARCHAR(64) DEFAULT NULL COMMENT '物流单号',
  `ship_time` DATETIME DEFAULT NULL COMMENT '发货时间',
  `pay_time` DATETIME DEFAULT NULL,
  `close_time` DATETIME DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_no` (`order_no`),
  KEY `idx_user` (`user_id`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表结构模板（真实数据在 mall_order_0/1）';

USE `mall_order_0`;
DROP TABLE IF EXISTS `t_order_0`;
DROP TABLE IF EXISTS `t_order_1`;
DROP TABLE IF EXISTS `t_order_2`;
DROP TABLE IF EXISTS `t_order_3`;
CREATE TABLE `t_order_0` LIKE `mall_admin`.`t_order_template`;
CREATE TABLE `t_order_1` LIKE `mall_admin`.`t_order_template`;
CREATE TABLE `t_order_2` LIKE `mall_admin`.`t_order_template`;
CREATE TABLE `t_order_3` LIKE `mall_admin`.`t_order_template`;

USE `mall_order_1`;
DROP TABLE IF EXISTS `t_order_0`;
DROP TABLE IF EXISTS `t_order_1`;
DROP TABLE IF EXISTS `t_order_2`;
DROP TABLE IF EXISTS `t_order_3`;
CREATE TABLE `t_order_0` LIKE `mall_admin`.`t_order_template`;
CREATE TABLE `t_order_1` LIKE `mall_admin`.`t_order_template`;
CREATE TABLE `t_order_2` LIKE `mall_admin`.`t_order_template`;
CREATE TABLE `t_order_3` LIKE `mall_admin`.`t_order_template`;

-- ------------------------- 订单演示数据（按分片键写入对应物理表） -------------------------
DROP PROCEDURE IF EXISTS `seed_orders`;
DELIMITER $$
CREATE PROCEDURE `seed_orders`()
BEGIN
  DECLARE i INT DEFAULT 1;
  DECLARE uid BIGINT;
  DECLARE dname VARCHAR(30);
  DECLARE tname VARCHAR(30);
  DECLARE nickname VARCHAR(50);
  DECLARE pid BIGINT;
  DECLARE pname VARCHAR(100);
  DECLARE pcover VARCHAR(500);
  DECLARE pprice DECIMAL(10,2);
  DECLARE st TINYINT;
  DECLARE otype TINYINT;
  DECLARE ctime DATETIME;
  DECLARE qty INT;
  DECLARE disc DECIMAL(10,2);
  DECLARE total DECIMAL(10,2);
  DECLARE pay DECIMAL(10,2);
  WHILE i <= 64 DO
    -- 会员 1~16 轮流下单，保证 8 个分片都有数据
    SET uid = ((i - 1) % 16) + 1;
    SET dname = IF(uid % 2 = 0, 'mall_order_0', 'mall_order_1');
    SET tname = CONCAT('t_order_', ((uid % 8) DIV 2));
    SELECT nickname INTO nickname FROM mall_admin.member WHERE id = uid;
    SET pid = ((i * 3) % 20) + 1;
    SELECT name, cover, price INTO pname, pcover, pprice FROM mall_admin.product WHERE id = pid;
    SET qty = (i % 2) + 1;
    SET st = CASE WHEN i % 10 = 0 THEN 0 WHEN i % 7 = 0 THEN 2 WHEN i % 5 = 0 THEN 3 ELSE 1 END;
    SET otype = IF(i % 4 = 0, 2, 1);
    SET ctime = DATE_SUB(NOW(), INTERVAL (i % 7) DAY) - INTERVAL (i * 37 % 600) MINUTE;
    SET total = pprice * qty;
    SET disc = IF(i % 6 = 0, 50, 0);
    SET pay = total - disc;
    SET @sql = CONCAT('INSERT INTO `', dname, '`.`', tname,
      '` (id, order_no, user_id, member_nickname, product_id, product_name, product_image, quantity, unit_price, total_amount, discount_amount, pay_amount, coupon_id, status, order_type, receiver, phone, address, remark, pay_time, close_time, create_time, update_time) VALUES (',
      (100000 + i), ',', QUOTE(CONCAT('M', DATE_FORMAT(ctime, '%Y%m%d%H%i%s'), LPAD(i, 3, '0'))), ',', uid, ',', QUOTE(nickname), ',',
      pid, ',', QUOTE(pname), ',', QUOTE(pcover), ',', qty, ',', pprice, ',', total, ',', disc, ',', pay, ',NULL,', st, ',', otype, ',',
      QUOTE(CONCAT('会员', uid)), ',', QUOTE(CONCAT('138000010', LPAD(uid, 2, '0'))), ',', QUOTE('上海市浦东新区世纪大道 100 号'), ',NULL,',
      IF(st >= 1, QUOTE(DATE_ADD(ctime, INTERVAL 3 MINUTE)), 'NULL'), ',',
      IF(st = 2, QUOTE(DATE_ADD(ctime, INTERVAL 15 MINUTE)), 'NULL'), ',',
      QUOTE(ctime), ',', QUOTE(NOW()), ')');
    PREPARE s FROM @sql;
    EXECUTE s;
    DEALLOCATE PREPARE s;
    SET i = i + 1;
  END WHILE;
END$$
DELIMITER ;
CALL `seed_orders`();
DROP PROCEDURE `seed_orders`;

-- 校验分片数据分布
SELECT 'mall_order_0.t_order_0' AS shard, COUNT(*) AS cnt FROM mall_order_0.t_order_0
UNION ALL SELECT 'mall_order_0.t_order_1', COUNT(*) FROM mall_order_0.t_order_1
UNION ALL SELECT 'mall_order_0.t_order_2', COUNT(*) FROM mall_order_0.t_order_2
UNION ALL SELECT 'mall_order_0.t_order_3', COUNT(*) FROM mall_order_0.t_order_3
UNION ALL SELECT 'mall_order_1.t_order_0', COUNT(*) FROM mall_order_1.t_order_0
UNION ALL SELECT 'mall_order_1.t_order_1', COUNT(*) FROM mall_order_1.t_order_1
UNION ALL SELECT 'mall_order_1.t_order_2', COUNT(*) FROM mall_order_1.t_order_2
UNION ALL SELECT 'mall_order_1.t_order_3', COUNT(*) FROM mall_order_1.t_order_3;
