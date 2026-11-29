# 订单号接入雪花算法

## Context

用户希望订单模块加入雪花算法。代码核查发现：`MallOrder.id` 已通过 MyBatis-Plus `IdType.ASSIGN_ID` 使用雪花 ID，并通过 `ToStringSerializer` 避免前端 Long 精度丢失；仍需改造的是普通订单和秒杀订单的 `order_no`，它们目前分别使用“时间戳 + 随机数”。本次复用现有 MyBatis-Plus 雪花生成器，统一订单号生成方式，同时保持订单分片、MQ 事务和超时关单逻辑不变。

## 实施步骤

1. **共享雪花 ID 生成器**
   - 修改 `backend/src/main/java/com/mall/config/MybatisPlusConfig.java`。
   - 注册 MyBatis-Plus `DefaultIdentifierGenerator` 为 `IdentifierGenerator` Bean，并设置到现有 `GlobalConfig`，供 `ASSIGN_ID` 与业务订单号共用。
   - 项目排除了 `MybatisPlusAutoConfiguration`，因此需要显式装配；不自研雪花算法，不引入新的 ID 服务。

2. **普通订单使用雪花订单号**
   - 修改 `backend/src/main/java/com/mall/module/order/service/OrderService.java`。
   - 注入 `IdentifierGenerator`，将现有私有 `generateOrderNo()` 改为可复用的订单号生成方法，返回 `前缀 + identifierGenerator.nextId(order)` 的十进制字符串。
   - 普通订单使用 `M` 前缀；仍在发送事务消息或执行本地降级事务前只生成一次，保证 MQ 消息、数据库和返回值使用同一订单号。
   - 删除不再使用的 Hutool 时间、随机数导入。

3. **秒杀订单复用同一生成器**
   - 修改 `backend/src/main/java/com/mall/module/seckill/service/SeckillService.java` 的 `doBuy(...)`。
   - 用 `OrderService` 的统一方法替换 `S + currentTimeMillis + 随机数`，保留 `S` 前缀。
   - 不改 Redisson 锁、原子扣库存、限购和超时调度。

## 明确不变

- 分片键仍为 `user_id`：分库 `user_id % 2`、分表 `(user_id % 8) / 2`，绝不改为按雪花订单 ID 取模。
- `MallOrder.id` 继续使用现有 `ASSIGN_ID`；`orderNo` 本身为 String，前端无需修改。
- `order_no VARCHAR(32)` 足够容纳 `M/S + 最多 19 位数字`，无需 DDL 或索引变更。
- 不扩展 Redis/ZooKeeper 动态 workerId 分配等多实例设施；沿用当前 MyBatis-Plus 默认节点标识机制。

## 验证

1. 停止占用 8080 的后端进程后，使用项目指定 JDK 21 和 Maven 本地仓库执行 `package -DskipTests`，确认编译通过。
2. 重启后端，分别创建一笔普通订单和一笔秒杀订单，检查：
   - 订单号分别匹配 `^M\d+$`、`^S\d+$`，长度不超过 20；
   - 数据库 `id` 非空，返回值中的 `id` 和 `orderNo` 均为字符串；
   - 能按订单号查询、支付或超时关闭，MQ 不可用时本地降级链路仍正常。
3. 选择奇偶不同的 `user_id` 下单并查询 8 张物理表，确认订单仍由 `user_id` 路由，没有因本次改造改变分片落点。
