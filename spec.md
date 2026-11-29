# AI 商城 C 端用户商城 — 实现规范（Spec）

## 1. 背景与目标
当前项目只有「运营管理后台」，订单/秒杀/领券都是运营在后台用「模拟」按钮代用户操作（手填收货人），缺少真实 C 端体验。
本规范在**不破坏现有后台**的前提下，新增一套完整的 C 端用户商城，对标真实电商：会员登录 → 逛商品 → 领券 → 抢秒杀 → 加购物车 → 选地址/优惠券下单 → 支付 → 运营按地址发货 → 用户确认收货。

同时补齐三个缺口：
1. **收货地址 + 发货/收货流程**：用户管理地址，运营看到地址后填物流单号发货，用户确认收货。
2. **优惠券适用范围**：区分「全员券」与「指定会员券」。
3. **秒杀对真实用户开放**：上架后用户在 C 端可见可抢。

## 2. 角色与鉴权模型（核心决策）
- JWT 增加 `ut`（userType）claim：`admin` / `user`。
- `JwtAuthFilter` 按 `ut` 分支加载用户：`admin` → 查 `sys_user`（现有逻辑），`user` → 查 `member`。
- `LoginUser` 增加 `userType` 字段；授予 `ROLE_ADMIN` 或 `ROLE_USER`。
- `SecurityConfig` 开启 `@EnableMethodSecurity`，用 `@PreAuthorize` 做接口级角色隔离：
  - 现有后台控制器加类级 `@PreAuthorize("hasRole('ADMIN')")`（`AuthController` 仅在 logout/info/profile 上加，login/public-key 保持 `@NoLogin` 不加注解）。
  - 新增 C 端控制器类级 `@PreAuthorize("hasRole('USER')")`；其中浏览类接口（商品列表/详情、秒杀列表）方法级叠加 `@NoLogin` + `@PreAuthorize("permitAll()")`，未登录也能逛。
- 前端用同一套 token / axios；登录返回 `userType`，路由按角色分流。

## 3. 数据库变更（`sql/`）
新增 `sql/migration_mall_c_end.sql`（用于已运行库），并同步修改 `sql/init.sql`（用于全新初始化）。

**mall_admin 库：**
- `member` 增列 `password VARCHAR(100)`（BCrypt，`@JsonIgnore`）。给 16 个演示会员统一写入 `123456` 的 BCrypt 哈希（复用 admin 的哈希串）。
- 新建 `member_address`：`id, user_id, receiver, phone, province, city, district, detail, is_default, create_time, update_time`。
- 新建 `cart`：`id, user_id, product_id, quantity, create_time, update_time`，唯一键 `(user_id, product_id)`。
- `coupon` 增列 `target_type TINYINT DEFAULT 0`（0 全员 1 指定会员）、`target_member_ids VARCHAR(500)`（逗号分隔 member id，仅 target_type=1 有效）。种子数据中 1~2 张设为指定会员券。
- 字典 `order_status` 增项「已发货 = 4」。
- `t_order_template` 增列 `tracking_no VARCHAR(64)`、`ship_time DATETIME`。

**订单分库（mall_order_0 / mall_order_1 各 4 张表）：**
- 对 `t_order_0..3`（两个库共 8 张）执行 `ADD COLUMN tracking_no, ADD COLUMN ship_time`。

## 4. 后端变更清单

### 4.1 鉴权基础（先做）
- [security/JwtTokenProvider.java](file:///C:/Users/xly/Desktop/ai商城/backend/src/main/java/com/mall/security/JwtTokenProvider.java)：`createToken` 增加 `userType` 形参，写入 claim `ut`；旧调用方传 `admin`。
- [security/LoginUser.java](file:///C:/Users/xly/Desktop/ai商城/backend/src/main/java/com/mall/security/LoginUser.java)：增加 `userType`。
- [security/JwtAuthFilter.java](file:///C:/Users/xly/Desktop/ai商城/backend/src/main/java/com/mall/security/JwtAuthFilter.java)：注入 `MemberMapper`；读 `ut`，`user` 时查 `member`（校验 status=1），构建 `LoginUser(userType=user, role=USER)`。
- [security/SecurityUtils.java](file:///C:/Users/xly/Desktop/ai商城/backend/src/main/java/com/mall/security/SecurityUtils.java)：增加 `getUserType()`。
- [security/SecurityConfig.java](file:///C:/Users/xly/Desktop/ai商城/backend/src/main/java/com/mall/security/SecurityConfig.java)：类上加 `@EnableMethodSecurity`。
- 现有控制器加 `@PreAuthorize`（`AuthController` 仅方法级）。
- [module/auth/vo/LoginVO.java](file:///C:/Users/xly/Desktop/ai商城/backend/src/main/java/com/mall/module/auth/vo/LoginVO.java)：增加 `userType`。

### 4.2 会员登录与注册
- `Member.java`：增 `password`（`@JsonIgnore`）。
- 新建 `MemberAuthService`（module/member/service）：`login`（RSA 解密 → BCrypt 校验 → 发 `ut=user` token → 写 Redis → 返回 LoginVO，含 IP 属地）、`register`（BCrypt 加密入库）、`logout`、`currentMember`。复用 `RsaService/PasswordEncoder/JwtTokenProvider/TokenStore/IpLocationService`。
- 新建 `MemberAuthController` `/api/mall/auth`：`POST /login`、`POST /register`（`@NoLogin`），`POST /logout`、`GET /info`（USER）。

### 4.3 收货地址
- 新建 `MemberAddress` 实体 + `MemberAddressMapper` + `MemberAddressService` + `MallAddressController` `/api/mall/address`（USER）：
  `GET /list`、`GET /{id}`、`POST`、`PUT /{id}`、`DELETE /{id}`、`PUT /{id}/default`。全部以 `SecurityUtils.getUserId()` 限定数据范围；设默认时先把该用户其它地址置为非默认。

### 4.4 购物车
- 新建 `Cart` 实体 + `CartMapper` + `CartService` + `MallCartController` `/api/mall/cart`（USER）：
  `GET /list`（带商品快照）、`POST /add`（存在则累加）、`PUT /{id}`（改数量）、`DELETE /{id}`、`DELETE /clear`。

### 4.5 优惠券适用范围
- `Coupon.java`：增 `targetType`、`targetMemberIds`。
- `CouponService`：
  - 新增 `listAvailableForMember(memberId)`：`status=1` 且时间有效且（`target_type=0` 或 `FIND_IN_SET(memberId, target_member_ids)`）。
  - `receive` 增加：若 `target_type=1`，校验当前 memberId 在目标列表内。
- 新建 `MallCouponController` `/api/mall/coupons`（USER）：`GET /available`（当前用户可领）、`POST /{id}/receive`、`GET /mine`、`GET /usable?amount=`（结算页用）。
- 后台 `CouponController.save/update` 已直接接收实体，无需改；前端表单补字段即可。

### 4.6 订单发货/确认收货
- `MallOrder.java`：增 `trackingNo`、`shipTime`。
- `OrderService`：
  - 增 `ship(id, trackingNo)`：校验 status=1 → 置 4、写 tracking_no、ship_time。
  - 增 `confirm(id)`：校验 status=4 → 置 3（已完成）。
  - 增 `getMyOrder(id, userId)`：取单并校验归属，否则抛「无权操作」。
- 后台 `OrderController`：增 `PUT /{id}/ship`（ADMIN）。
- `MallOrderController` `/api/mall/orders`（USER）：`POST`（下单，从地址解析收货人）、`GET /page`（仅本人）、`GET /{id}`、`PUT /{id}/pay`、`PUT /{id}/confirm`、`PUT /{id}/cancel`。
  - 复用现有 `OrderService.create(OrderCreateDTO)`：控制器把当前 userId 写入 `memberId`，用 `addressId` 查出 `receiver/phone/address` 填入 dto，从而零改动复用下单（含优惠券核销、扣库存、事务消息/降级）。
  - 购物车结算：传入 `cartIds`，逐行生成订单后清除已结算购物车行。

### 4.7 秒杀对真实用户开放
- 重构 `SeckillService.buy`：抽出 `doBuy(activityId, memberId, quantity, receiver, phone, address)` 内核；现有 `buy` 与新方法共用。
- 新增 `buyForMember(activityId, dto)`：memberId 取自 `SecurityUtils`，`addressId` 解析地址，调用 `doBuy`。
- 新建 `MallSeckillController` `/api/mall/seckill`：`GET /available`（`@NoLogin`）、`POST /{id}/buy`（USER）。

### 4.8 C 端商品浏览
- 新建 `MallProductController` `/api/mall/products`：`GET /page`（`@NoLogin`，强制 status=1，支持 keyword/categoryId）、`GET /{id}`（`@NoLogin`）、`GET /categories`（`@NoLogin`，返回启用分类树）。复用 `ProductService` / `CategoryService`。

## 5. 前端变更清单（同一前端工程，新增 `/mall` 路由组）

### 5.1 基础设施
- `src/store/user.js`：user 状态增 `userType`；新增 `loginMember(form)` 调 `/api/mall/auth/login`；新增 `isMember` getter；登出清理同前。
- `src/utils/request.js`：保持单实例（token 通用），无需改动。
- `src/api/index.js`：追加 mall 全部接口函数（会员鉴权、商品、优惠券、秒杀、购物车、地址、我的订单）。
- `src/router/index.js`：新增 `MallLayout` 路由组 `/mall`（首页/详情/领券/秒杀/购物车/结算/我的订单/地址/个人中心）；守卫按 `userType` 分流（admin→`/dashboard`，member→`/mall`）；`/mall` 浏览页 meta `publicMall` 免登录，购物车/订单/地址 `requiresAuth`。

### 5.2 新增页面（`src/views/mall/`）+ `MallLayout.vue`
- `MallLayout.vue`：顶部导航（Logo、首页/秒杀/领券、搜索框、购物车图标、用户下拉）。
- `Home.vue`：分类筛选 + 商品网格 + 秒杀横幅入口。
- `ProductDetail.vue`：商品图/价/库存/描述，「加入购物车」「立即购买」。
- `CouponCenter.vue`：可领券列表（标全员/指定会员）、「立即领取」、「我的券」。
- `SeckillZone.vue`：进行中秒杀卡片（倒计时）、「立即抢购」。
- `Cart.vue`：购物车列表（勾选、改数量、删除）、「去结算」。
- `Checkout.vue`：选择收货地址 + 选择可用优惠券 + 备注 + 提交订单。
- `MyOrders.vue`：我的订单 tab（待支付/已支付/已发货/已完成），操作：支付/取消/确认收货，查看物流单号。
- `Address.vue`：地址 CRUD + 设默认。
- `Profile.vue`：会员信息 + 入口聚合。

### 5.3 登录页改造
- `views/login/index.vue`：顶部 tab 切换「运营后台 / 会员商城」。会员模式调用 `loginMember`，展示演示账号 `m1001 / 123456`（及列表）。登录成功按角色 redirect。

### 5.4 后台页面改造
- `views/order/index.vue`：列表加「发货」按钮（仅已支付），弹窗填物流单号 → 调发货接口；状态列加「已发货」标签；详情抽屉展示收货地址 + 物流单号 + 发货时间。
- `views/coupon/index.vue`：表单加「适用范围」单选（全员 / 指定会员），指定会员时显示会员多选 → `target_member_ids`。

## 6. 不做的事（明确边界）
- 不接入真实支付/真实物流（保留「模拟支付」按钮，与现有一致）。
- 不拆新前端工程，复用现有 Vue3 工程。
- 不引入新中间件（复用现有 Redisson/RocketMQ/Redis/MinIO）。
- 不破坏现有后台接口与页面的既有行为。
- 不做 git commit/push（用户自行上传）。

## 7. 验证步骤（完成后必跑）
1. 对运行中的本地 MySQL（`127.0.0.1:3307`，mall/mall123456）执行迁移 SQL：`mall_admin`、`mall_order_0`、`mall_order_1`。
2. 停掉运行中的后端 jar → `mvn package`（用 settings 镜像）→ 重启后端。
3. 重启前端 dev server。
4. 端到端：
   - 会员 `m1001/123456` 登录 → 进 `/mall` 首页。
   - 逛商品 → 加购 → 新增收货地址 → 领券（领一张全员券、确认指定会员券的可见性）→ 秒杀专区抢购 1 单 → 购物车结算（选地址+券）→ 支付。
   - 运营 `admin/123456` 登录 → 订单管理看到收货地址 → 填物流单号发货 → 状态变已发货。
   - 会员「我的订单」看到物流单号 → 确认收货 → 状态变已完成。
5. 浏览器打开 `http://127.0.0.1:5173/#/mall` 截图确认页面可用。

## 8. 风险与回滚
- 风险：`@EnableMethodSecurity` 开启后若某后台方法漏加注解且依赖登录态，可能 403。→ 所有后台控制器统一加类级注解，`AuthController` 单独处理，编译后逐个冒烟后台页面。
- 风险：订单表加列需跨 2 库 8 表，漏改会导致 `tracking_no` 插入失败。→ 迁移脚本用循环覆盖 8 张表并验证 `SHOW COLUMNS`。
- 回滚：SQL 迁移可逆（DROP 新列/表）；前端为新增路由，不影响后台路由；后端新增控制器不影响旧接口。
