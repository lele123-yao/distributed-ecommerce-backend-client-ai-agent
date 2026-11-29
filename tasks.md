# 任务清单（Tasks）

按依赖顺序执行，每项完成后勾选。所有代码注释用中文。

## 阶段 A：数据库迁移
- [x] A1. 编写 `sql/migration_mall_c_end.sql`：member 加 password + 种子哈希；建 member_address、cart；coupon 加 target_type/target_member_ids + 种子；t_order_template 与 8 张物理表加 tracking_no/ship_time；字典加「已发货=4」；同步修改 `sql/init.sql`。
- [x] A2. 对运行中的本地 MySQL 执行迁移（mall_admin / mall_order_0 / mall_order_1），验证列与表存在。

## 阶段 B：后端鉴权角色拆分（基础）
- [x] B1. `JwtTokenProvider` 增加 userType claim；`LoginUser` 加 userType；`SecurityUtils` 加 getUserType。
- [x] B2. `JwtAuthFilter` 按 ut 分支加载 member；`SecurityConfig` 开 `@EnableMethodSecurity`；现有控制器加 `@PreAuthorize`；`LoginVO` 加 userType。
- [x] B3. 编译通过：`mvn -DskipTests compile`，冒烟 admin 登录与一个后台接口仍 200。

## 阶段 C：后端会员登录/地址/购物车
- [x] C1. `Member` 加 password；新建 `MemberAuthService` + `MemberAuthController`（login/register/logout/info）。
- [x] C2. 新建 MemberAddress 实体/mapper/service + `MallAddressController`。
- [x] C3. 新建 Cart 实体/mapper/service + `MallCartController`。

## 阶段 D：后端优惠券范围 / 订单发货 / 秒杀 C 端 / 商品浏览
- [x] D1. `Coupon` 加 target 字段；`CouponService` 加 listAvailableForMember + receive 校验；新建 `MallCouponController`。
- [x] D2. `MallOrder` 加 trackingNo/shipTime；`OrderService` 加 ship/confirm/getMyOrder；后台 `OrderController` 加 ship；新建 `MallOrderController`。
- [x] D3. 重构 `SeckillService` 抽 doBuy + buyForMember；新建 `MallSeckillController`。
- [x] D4. 新建 `MallProductController`（商品列表/详情/分类，浏览免登录）。
- [x] D5. 后端整体 `mvn package` 成功，停旧 jar 启新 jar，冒烟 `/api/mall/products/page` 免登录返回数据。

## 阶段 E：前端 C 端
- [x] E1. `store/user.js` 加 userType + loginMember；`api/index.js` 追加 mall 接口；`router/index.js` 加 `/mall` 路由组与角色守卫。
- [x] E2. `MallLayout.vue` + Home/ProductDetail/CouponCenter/SeckillZone 页面。
- [x] E3. Cart/Checkout/Address/MyOrders/Profile 页面。
- [x] E4. 登录页加「后台/会员」切换 tab。
- [x] E5. 后台 order 页加发货弹窗与地址/物流展示；coupon 表单加适用范围。

## 阶段 F：联调验证与交付
- [x] F1. 端到端跑通：会员登录→加购→地址→领券→秒杀→结算→支付；admin 发货；会员确认收货。
- [x] F2. 打开 `http://127.0.0.1:5173/#/mall` 确认页面渲染正常。
- [x] F3. 更新 README 补充 C 端功能与演示账号；确认 `start.bat` 一键启动仍可用。
