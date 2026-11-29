# AI 商城（SpringBoot + Vue3 分布式电商：运营后台 + C 端会员商城）

一套前后端分离的电商系统，同一工程内包含 **运营管理后台** 与 **C 端会员商城（H5 风格）**，全部业务代码手写实现（未基于任何开源后台模板/脚手架直接改造）。
后台覆盖「商品/分类/品牌、数据字典、优惠券、秒杀、订单、会员」六大运营模块，C 端实现「注册登录 → 逛商品 → 领券 → 加购 → 填收货地址 → 结算支付 → 运营发货 → 确认收货」的真实电商闭环，并实现了
**JWT + Redis 黑名单鉴权、Caffeine + Redis 两级缓存、Redisson 分布式锁与防重锁、ShardingSphere 订单分库分表、
RocketMQ 事务消息与延迟消息、GeoIP + 淘宝接口双降级 IP 属地解析、MinIO 文件存储、全局统一返回与异常处理** 等后端面试高频亮点。

启动后即可正常登录、点击菜单、搜索、分页、弹窗新增/编辑、上传图片，不是静态空壳页面。

---

## 一、技术栈与版本

### 后端

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 21 | LTS |
| Spring Boot | 3.3.5 | Web / 基础框架 |
| Spring Security | 6.3.x | 登录安全框架（随 Boot 内置） |
| MyBatis-Plus | 3.5.9 | ORM（分页插件需额外引入 `mybatis-plus-jsqlparser`） |
| MySQL | 8.0+ | 运营库 + 2 个订单分库 |
| Redis | 6.x / 7.x | 登录态、缓存、分布式锁、超时关单降级 |
| RocketMQ | 5.3.2 | 事务消息（下单）+ 延迟消息（超时关单） |
| Redisson | 3.34.1 | 分布式锁 / 防重锁 |
| ShardingSphere | 5.5.2 | 订单 2 库 × 4 表分片（Java API 配置） |
| Caffeine | 3.1.x | 本地一级缓存 |
| JJWT | 0.12.6 | JWT 签发与解析 |
| MinIO | 8.5.12 | 对象存储（图片上传，MinIO 不可用时自动降级本地） |
| Hutool | 5.8.32 | 工具库 |
| ip2region | 2.7.0 | 离线 GeoIP 属地库 |

### 前端

| 组件 | 版本 |
| --- | --- |
| Vue | 3.4.38 |
| Vite | 5.4.2 |
| Element Plus | 2.8.1 |
| Pinia | 2.2.2 |
| Vue Router | 4.4.3（hash 模式） |
| Axios | 1.7.5 |
| ECharts | 5.5.1 |
| jsencrypt | 3.3.2（RSA 加密密码） |
| dayjs | 1.11.x |

---

## 二、目录结构

```
ai商城/
├── backend/                     # SpringBoot 后端
│   ├── src/main/java/com/mall/
│   │   ├── aspect/              # @RepeatSubmit 防重提交切面（Redisson）
│   │   ├── cache/               # Caffeine + Redis 两级缓存
│   │   ├── common/              # Result / PageResult / 全局异常 / 常量
│   │   ├── config/              # 数据源、ShardingSphere、Redisson、MinIO 等配置
│   │   ├── file/                # 文件上传（MinIO + 本地降级）
│   │   ├── ip/                  # IP 属地解析（GeoIP → 淘宝接口降级）
│   │   ├── module/              # 业务模块：auth/category/brand/product/dict/coupon/seckill/order/member/cart/dashboard
│   │   ├── mq/                  # RocketMQ 事务消息生产者/监听器/消费者
│   │   └── security/            # JWT 过滤器、TokenStore、@NoLogin、Security 配置
│   └── src/main/resources/
│       ├── application.yml      # 全部配置（数据源/Redis/JWT/RSA/MinIO/分片）
│       └── ip2region/ip2region.xdb
├── frontend/                    # Vue3 前端
│   └── src/
│       ├── api/                 # 全部接口封装
│       ├── components/          # ImageUpload 等
│       ├── layout/              # 后台布局（侧边栏）+ C 端布局（MallLayout 顶部导航）
│       ├── router/              # 路由与登录守卫（含 /mall 路由组与角色隔离）
│       ├── store/               # Pinia（后台/会员双登录态、RSA 加密）
│       ├── styles/              # 全局样式
│       └── views/
│           ├── ...              # 后台：登录/仪表盘/商品/分类品牌/字典/优惠券/秒杀/订单/会员
│           └── mall/            # C 端：首页/商品详情/领券中心/秒杀专区/购物车/结算/我的订单/收货地址/个人中心
├── sql/init.sql                 # 一键初始化：建库、建表、演示数据（含 C 端所需字段与表）
├── sql/migration_mall_c_end.sql # C 端能力增量迁移（已建库的环境执行这一个即可，幂等）
├── docker-compose.yml           # MySQL + Redis + MinIO + RocketMQ（可选）
├── start.bat / start-backend.bat / start-frontend.bat / start-mq.bat
├── .gitignore
└── README.md
```

---

## 三、环境准备

| 软件 | 建议版本 | 备注 |
| --- | --- | --- |
| JDK | 21 | 必须 17+ |
| Maven | 3.9+ | 或用 IDEA 内置 Maven |
| Node.js | 18+（建议 20） | 前端构建 |
| MySQL | 8.0+ | 默认端口 3307（可在 `application.yml` 修改） |
| Redis | 6.x / 7.x | 默认 127.0.0.1:6379，无密码 |
| MinIO | 建议启动 | 图片存储；未启动时自动降级为本地磁盘 |
| RocketMQ | 5.3.2 | NameServer 9876 / Broker 10911；未启动时自动降级 Redis 关单 |

> 本项目默认连接：MySQL `127.0.0.1:3307`，账号 `mall / mall123456`；Redis `127.0.0.1:6379` db0。
> 如端口不同，只改 `backend/src/main/resources/application.yml` 即可。
>
> 本地开发目录 `.tools` 已内置 JDK 21、MinIO 服务端、RocketMQ 5.3.2（均已在本地验证可运行），
> `start-*.bat` 会自动使用内置组件；该目录已在 `.gitignore` 中排除、不会提交到远端，克隆后按上文自行安装即可。

### 1. 初始化数据库

用 root 账号执行：

```bash
mysql -h127.0.0.1 -P3307 -uroot -p < sql/init.sql
```

脚本会完成：

- 创建运营库 `mall_admin`、订单分库 `mall_order_0` / `mall_order_1`；
- 创建应用账号 `mall / mall123456` 并授权；
- 建表并写入演示数据（商品、分类、品牌、字典、优惠券、秒杀活动、会员、会员收货地址、订单等）。

> **已有旧库（只有运营后台）升级到 C 端**：不要重跑 `init.sql`（会清空数据），执行增量迁移即可（脚本幂等，可重复执行）：
>
> ```bash
> mysql --host=127.0.0.1 --port=3307 --user=root --password --default-character-set=utf8mb4 --database=mall_admin < sql/migration_mall_c_end.sql
> ```
>
> 脚本会为 `member` 补 `password` 并回填演示密码、新建 `member_address` / `cart` 表、
> 为 `coupon` 补 `target_type` / `target_member_ids`、为订单模板与 8 张物理订单表补 `tracking_no` / `ship_time`、
> 字典补「已发货=4」，末尾输出各校验项的 `ok=1`。

### 2. Redis 开启过期事件监听（超时关单降级兜底）

订单超时自动关单优先使用 RocketMQ 延迟消息；当 MQ 未启动/投递失败时降级为 Redis 过期事件，
因此建议同时开启 Redis key 过期事件通知：

```bash
# 临时生效
redis-cli config set notify-keyspace-events Ex
# 永久生效：在 redis.conf 中增加
notify-keyspace-events Ex
```

### 3. MinIO（推荐启动）

```bash
# Windows：仓库内已带启动脚本，也可手动执行
.tools\minio.exe server .tools\minio-data --address ":9000" --console-address ":9001"
```

默认 `http://127.0.0.1:9000`，账号密码 `minioadmin / minioadmin`，Bucket `mall-images`
（程序首次上传时自动创建，并设置只读匿名访问策略，前端可直接预览图片）。
**MinIO 未启动时上传接口不会报错，会降级写入 `backend/uploads` 并通过 `/uploads/**` 访问**，演示不受影响。

### 4. RocketMQ（推荐启动）

RocketMQ 5.3.2 发行版解压在 `.tools/rocketmq`（`start-mq.bat` 会自动检测并启动），手动启动方式：

```bash
cd .tools\rocketmq\rocketmq-all-5.3.2-bin-release\bin
# 1) 启动 NameServer（窗口一）
mqnamesrv.cmd
# 2) 启动 Broker（窗口二，-n 指定 NameServer 地址）
mqbroker.cmd -n 127.0.0.1:9876 -c ..\conf\broker.conf
```

- 端口：NameServer `9876`，Broker `10911`；
- 自动创建 Topic（`mall-order-tx-topic`、`mall-order-timeout-topic`）与消费组；
- `mall.rocketmq.enabled=false` 或 MQ 未启动时，下单自动降级为本地事务，超时关单降级 Redis 监听，站点不会报错。

---

## 四、启动步骤

### 方式一：使用脚本（Windows，最快）

1. 双击 `start-backend.bat`：自动打包（首次）并启动后端，端口 8080；
2. 双击 `start-frontend.bat`：首次自动 `npm install`，然后启动前端，端口 5173；
3. 双击 `start-mq.bat`：启动本地 RocketMQ（NameServer + Broker 两个窗口），不启动时自动降级；
4. 或直接双击 `start.bat`：自动拉起 MinIO / RocketMQ（若未运行）以及前后端，并打开浏览器。

### 方式二：手动启动

后端：

```bash
cd backend
mvn -DskipTests package
java -Dfile.encoding=UTF-8 -jar target/mall-admin.jar
# 或者开发模式：mvn spring-boot:run
```

前端：

```bash
cd frontend
npm install
npm run dev
```

访问：

| 入口 | 地址 | 演示账号 |
| --- | --- | --- |
| 运营管理后台 | `http://127.0.0.1:5173/#/login` | `admin` / `123456` |
| C 端会员商城 | `http://127.0.0.1:5173/#/mall`（或 `#/mall/home`） | `m1001` / `123456`（林晚晚） |
| C 端会员注册 | `#/login?mode=member` → 切换到「会员商城」tab → 注册 | — |

> 登录页顶部有「运营后台 / 会员商城」两个 tab，可用同一页面切换身份登录；
> 后台与会员是两套相互隔离的登录态：会员 Token 访问后台接口返回 403，运营 Token 同样进不了 C 端私有页面。

---

## 五、核心亮点（面试可讲）

### 1. JWT + SpringSecurity + Redis 黑名单鉴权

- 登录成功后签发 JWT（jti 唯一标识），同时在 Redis 写入 `mall:auth:token:{jti}`，
  **TTL 与 JWT 过期时间严格一致（120 分钟）**，避免“JWT 还有效但 Redis 已过期”的脏状态；
- 自定义 `JwtAuthFilter` 解析 Token，校验 Redis 登录态后**手动向 SecurityContextHolder 写入认证信息**；
- 主动登出：删除登录态并写入 `mall:auth:blacklist:{jti}` 黑名单，Token 立即失效；
- `@NoLogin` 注解 + HandlerMapping 解析 Controller 方法，实现接口级放行（登录、公钥接口）；
- Redis 故障降级策略为 **fail-closed**：Redis 不可用时不再信任任何 JWT，直接返回“认证服务暂不可用”，
  防止无法登出的 Token 持续生效；`application.yml` 中已给出哨兵（sentinel）配置示例，生产可直接切换。

### 2. Caffeine + Redis 两级缓存（数据字典 / 商品分类）

- 读路径：**本地 Caffeine（300s）→ Redis（1800s）→ DB**，DB 回源时用 Redisson 锁防止缓存击穿；
- 缓存穿透防护：空值占位 `__NULL__`（60s），避免恶意 ID 反复打库；
- 缓存 Key 统一收敛在 `CacheKeys` / `RedisKeys`，避免散落魔法字符串；
- 字典变更、刷新缓存按钮会同时清理本地与 Redis 缓存。

### 3. Redisson 分布式锁

- **秒杀下单**：`tryLock(2s 等待, 10s 持有)` 按活动维度加锁 → 校验库存与限购 → `UPDATE ... SET stock = stock - n WHERE stock >= n`
  原子扣减，双层保障不超卖；
- **防重提交**：`@RepeatSubmit(seconds = 3)` + 用户 + 接口 + 参数 生成唯一 Key，
  下单、领取优惠券接口在时间窗口内只允许成功提交一次（成功不主动解锁，TTL 自动释放；失败立即解锁方便重试）。

### 4. ShardingSphere 分库分表（订单）

- 逻辑表 `t_order` → 物理 `mall_order_0/1` 两个库 × 每库 4 张表，共 8 张；
- 分片键 `user_id`：库 = `user_id % 2`，表 = `user_id % 8 / 2`；
- 使用 Java API（`ShardingSphereDataSourceFactory`）配置，自定义 `StandardShardingAlgorithm`，
  无分片键的运营端分页/统计自动广播到 8 个分片并在内存归并；
- 踩坑记录：分片聚合必须“裸写” `SUM(...)`，不能包 `IFNULL()`，否则 ShardingSphere 不识别为聚合列，会返回多行。

### 5. GeoIP + 淘宝接口双降级 IP 属地解析

- 优先使用本地 `ip2region.xdb` 离线库解析（加载到内存，零网络依赖）；
- 本地库解析失败/不在库内时，降级调用淘宝公开 IP 接口；
- 外部接口设置 800ms 超时 + 异常捕获，**任何异常都不会阻塞登录主流程**，最差返回“未知”。

### 6. 全局统一返回 + 全局异常处理

- 所有接口统一返回 `Result{code, msg, data}`，分页统一 `PageResult{records, total, pageNum, pageSize}`；
- `@RestControllerAdvice` 区分：业务异常（`BusinessException`）、参数校验异常（`MethodArgumentNotValidException` 等）、
  系统未知异常，统一格式化提示，**不向前端暴露异常堆栈**；
- 前端 axios 拦截器统一处理：`code != 200` 弹提示，401 清理登录态并跳转登录页。

### 7. RocketMQ 事务消息 + 延迟消息

- **事务消息（下单）**：`OrderMqProducer` 先发送半消息，RocketMQ 回调 `OrderTxListener.executeLocalTransaction`
  执行本地事务（核销优惠券 → 原子扣库存 → 写订单，全部在 `OrderLocalTxService` 的 `@Transactional` 内），
  本地事务成功返回 `COMMIT_MESSAGE` 提交半消息，失败返回 `ROLLBACK_MESSAGE` 丢弃消息并把异常回传给前端；
  下游消费者 `mall-order-tx-consumer` 做幂等通知（Redis `setIfAbsent` 去重），体现 **本地事务与下游最终一致**；
- **延迟消息（超时关单）**：下单成功后投递延迟消息（默认延迟级别 6 = 2 分钟），
  消费者 `mall-order-timeout-consumer` 到期调用 `handleTimeout` 幂等关单，**无需轮询数据库、无需定时任务**；
- **双通道降级**：`mall.order.timeout-strategy=rocketmq` 时优先 MQ 延迟消息，MQ 不可用（未启动/投递异常）
  自动降级写入 Redis 超时 Key，由 `__keyevent@*__:expired` 监听器兜底关单；
- `mall.rocketmq.enabled=false` 可完全关闭 MQ 能力，验证降级链路。

### 8. 其他

- **RSA + BCrypt**：前端用公钥加密密码传输，后端私钥解密后用 BCrypt 比对，数据库不存明文；
- **Redis 过期监听兜底关单**：写入 `mall:order:timeout:{orderNo}`（TTL 2 分钟），
  监听 `__keyevent@*__:expired` 事件关闭未支付订单；支付/手动关单会删除该 Key（MQ 延迟消息为主链路）；
- **MinIO 文件存储**：商品图片、会员头像上传至 MinIO（Bucket 自动创建并设置匿名只读），MinIO 未启动时自动降级本地磁盘，前端回显不受影响。

---

## 六、C 端会员商城（对标真实电商的完整下单链路）

后台页面只是「运营视角」，用户真正下单要有一个买家页面。本项目在同一前端工程内新增了 `/mall` 路由组，
是可直接使用的 C 端商城，业务流程与真实电商一致：

```
会员注册/登录 → 逛首页/分类 → 商品详情 → 领券中心领券 → 加入购物车
   → 结算（选收货地址 + 选优惠券） → 提交订单（扣库存/核销券） → 模拟支付
   → 运营后台看到订单，填物流单号发货 → 会员在「我的订单」看到物流 → 确认收货（订单完成）
```

### 1. 收货地址：由买家自己填，不再让运营代填

- 会员在「收货地址」页自行维护省/市/区/详细地址、收货人、手机号，可设默认地址；
- 下单时直接选地址，后端把地址快照写入订单（`receiver / receiver_phone / receiver_address`），
  运营只在后台看到「这单发到哪、发给谁」；
- 运营发货：后台订单列表点「发货」填物流单号 → 订单状态变「已发货」，记录 `tracking_no / ship_time`；
- 会员端「我的订单」展示物流单号与发货时间，点「确认收货」→ 状态变「已完成」。

### 2. 优惠券：可上下架，且区分「全员券 / 指定会员券」

| 能力 | 说明 |
| --- | --- |
| 上下架 | 后台优惠券列表一键上架/下架，下架后 C 端领券中心不再展示 |
| 全员券 | `target_type=0`，所有会员都能领 |
| 会员券 | `target_type=1` + 指定会员 ID 列表，只有被指定的会员能领，其余会员领取时提示「该优惠券仅限指定会员领取」 |
| 领取防重 | Redisson 防重锁 + 数据库原子 `received+1`（`received < total` 才成功），不超发 |
| 使用 | 结算页只列出「未使用 + 满足门槛 + 在有效期内」的券，下单时按 `coupon_id` 核销 |

### 3. 秒杀：后台上下架活动，C 端真实抢购

- 后台维护秒杀活动（秒杀价、秒杀库存、限购、起止时间）并上架；
- C 端「限时秒杀」专区只展示**已上架且在活动时间内**的场次，带倒计时与抢购进度；
- 抢购走与后台一致的链路：Redisson 按活动加锁 → 校验限购 → `UPDATE ... WHERE stock >= n` 原子扣减 → 生成订单，
  不超卖；抢购时同样要选收货地址，成功后进入「我的订单」待支付。

### 4. C 端页面清单

| 页面 | 路由 | 说明 |
| --- | --- | --- |
| 商城首页 | `#/mall/home` | Banner、分类导航、商品瀑布流（免登录可浏览） |
| 商品详情 | `#/mall/product/:id` | 主图/价格/库存/描述、加购、立即购买 |
| 领券中心 | `#/mall/coupons` | 可领券列表 + 我的券（未使用/已使用），会员券仅本人可见 |
| 秒杀专区 | `#/mall/seckill` | 进行中/即将开始场次、倒计时、抢购 |
| 购物车 | `#/mall/cart` | 数量增减、删除、批量删除、去结算（需登录） |
| 结算页 | `#/mall/checkout` | 选地址、选券、金额明细、提交订单 |
| 我的订单 | `#/mall/orders` | 待支付/已支付/已发货/已完成筛选、支付、取消、确认收货、看物流 |
| 收货地址 | `#/mall/address` | 地址增删改、设默认 |
| 个人中心 | `#/mall/profile` | 昵称/手机号/头像修改、退出登录 |

> 所有 C 端接口在 `/api/mall/**` 下，统一用 `SecurityUtils.getMemberId()` 限定数据归属：
> 订单只能查自己的、地址/购物车只能操作自己的，越权一律 403。

---

## 七、功能清单

| 模块 | 功能 |
| --- | --- |
| 登录 | RSA 加密登录、JWT 鉴权、主动登出、IP 属地展示、演示账号填充 |
| 仪表盘 | 统计卡片、近 7 天订单趋势、订单状态分布、热销 TOP5、最新订单 |
| 商品管理 | 分页/关键词/分类/状态筛选、新增编辑弹窗、上下架、删除、图片上传回显 |
| 分类品牌 | 分类树形列表、新增子分类、编辑删除；品牌分页、LOGO 上传、状态切换 |
| 数据字典 | 字典类型 + 字典项两级管理、两级缓存、一键刷新缓存 |
| 优惠券 | 新增/上架/下架/删除、会员领取（Redisson 防重）、领取记录、发放进度 |
| 秒杀 | 活动管理（上下架）、抢购下单（Redisson 锁 + 库存原子扣减 + 限购） |
| 订单管理 | 多条件分页（订单号/状态/类型/会员/日期）、详情（含分片信息、收货人/地址/物流）、支付、关闭、发货（填物流单号）、模拟下单（MQ 事务消息 + 延迟关单） |
| 会员管理 | 分页搜索、新增编辑、头像上传、等级、启用/禁用、删除 |
| C 端：账号 | 会员注册/登录（RSA + BCrypt）、个人资料修改、退出登录 |
| C 端：购物 | 首页商品瀑布流、分类筛选、商品详情、购物车增删改、结算下单、模拟支付、取消订单 |
| C 端：优惠券 | 领券中心（全员券/定向券）、我的优惠券、结算时抵扣 |
| C 端：秒杀 | 秒杀专区（倒计时/进度）、限购抢购 |
| C 端：履约 | 收货地址管理（默认地址）、查看物流单号、确认收货 |

---

## 八、常见问题

1. **启动报 `Public Key Retrieval is not allowed`**：JDBC URL 已带 `allowPublicKeyRetrieval=true`，请勿删除；
2. **登录提示“认证服务暂不可用”**：检查 Redis 是否启动，本项目 Redis 故障时为保护状态（fail-closed）；
3. **订单超时没有自动关闭**：优先检查 RocketMQ 是否启动（`9876`/`10911` 端口、后端日志是否出现“延迟消息投递成功”）；
   降级链路还需确认 `notify-keyspace-events` 包含 `E`（keyevent）与 `x`（expired）；
4. **图片上传成功但访问 404**：确认 MinIO 已启动（`mall-images` 桶）或检查 `backend/uploads` 目录与 `/uploads/**` 映射；
5. **订单查询为空**：确认已执行 `sql/init.sql`（订单数据分布在 2 个库 8 张物理表中）；
6. **前端 401 频繁弹出**：Token 已过期或被登出，重新登录即可；
7. **日志提示“RocketMQ 生产者启动失败”**：MQ 未启动不影响使用，下单/关单会自动走降级链路，启动 `start-mq.bat` 后重启后端即可恢复。

---

## 八、说明

- 本项目为面试/学习用途，未接入真实支付、短信、邮件、ES 等重型组件（RocketMQ 仅用于订单事务/延迟消息演示）；
- 所有代码均为手写实现，关键业务逻辑已添加中文注释，便于阅读与讲解；
- 如需调整端口、账号、JWT 有效期、超时关单时间等，统一修改 `backend/src/main/resources/application.yml`。
