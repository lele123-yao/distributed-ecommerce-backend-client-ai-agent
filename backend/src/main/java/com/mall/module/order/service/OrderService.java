package com.mall.module.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mall.aspect.RepeatSubmit;
import com.mall.common.PageResult;
import com.mall.common.constant.RedisKeys;
import com.mall.common.exception.BusinessException;
import com.mall.config.properties.OrderProperties;
import com.mall.module.member.entity.Member;
import com.mall.module.member.mapper.MemberMapper;
import com.mall.mq.OrderMqProducer;
import com.mall.module.order.dto.OrderCreateDTO;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.mapper.OrderMapper;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 订单业务
 * 订单数据通过 ShardingSphere 路由到 2 库 8 表，分片键为 user_id
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final OrderMapper orderMapper;
    private final ProductMapper productMapper;
    private final MemberMapper memberMapper;
    private final StringRedisTemplate redisTemplate;
    private final OrderProperties orderProperties;
    private final OrderLocalTxService orderLocalTxService;
    private final OrderMqProducer orderMqProducer;
    private final IdentifierGenerator identifierGenerator;

    /**
     * 订单分页：无条件时 ShardingSphere 会广播到 8 个分片再归并分页
     */
    public PageResult<MallOrder> page(long pageNum, long pageSize, String orderNo, Integer status,
                                      Integer orderType, Long userId, String startDate, String endDate) {
        LocalDateTime start = parseStart(startDate);
        LocalDateTime end = parseEnd(endDate);
        Page<MallOrder> page = orderMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<MallOrder>()
                        .like(StringUtils.hasText(orderNo), MallOrder::getOrderNo, orderNo)
                        .eq(status != null, MallOrder::getStatus, status)
                        .eq(orderType != null, MallOrder::getOrderType, orderType)
                        .eq(userId != null, MallOrder::getUserId, userId)
                        .ge(start != null, MallOrder::getCreateTime, start)
                        .le(end != null, MallOrder::getCreateTime, end)
                        .orderByDesc(MallOrder::getCreateTime));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    public MallOrder detail(Long id) {
        MallOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        return order;
    }

    /**
     * 普通下单
     * 1. @RepeatSubmit（Redisson 防重锁）防止用户重复点击造成重复下单
     * 2. 优先走 RocketMQ 事务消息：半消息 -> 本地事务（核销优惠券/扣库存/写订单）-> 提交
     * 3. MQ 不可用时自动降级为本地事务，保证站点始终可用
     */
    @RepeatSubmit(seconds = 3, message = "请勿重复提交订单")
    public MallOrder create(OrderCreateDTO dto) {
        Product product = productMapper.selectById(dto.getProductId());
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        if (product.getStatus() == null || product.getStatus() != 1) {
            throw new BusinessException("商品已下架");
        }
        int quantity = dto.getQuantity() == null ? 1 : dto.getQuantity();
        if (product.getStock() == null || product.getStock() < quantity) {
            throw new BusinessException("商品库存不足");
        }

        Member member = memberMapper.selectById(dto.getMemberId());
        if (member == null) {
            throw new BusinessException("下单会员不存在");
        }

        BigDecimal total = product.getPrice().multiply(BigDecimal.valueOf(quantity));

        MallOrder order = new MallOrder();
        order.setOrderNo(generateOrderNo(order, "M"));
        order.setUserId(dto.getMemberId());
        order.setMemberNickname(member.getNickname());
        order.setProductId(product.getId());
        order.setProductName(product.getName());
        order.setProductImage(product.getCover());
        order.setQuantity(quantity);
        order.setUnitPrice(product.getPrice());
        order.setTotalAmount(total);
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setPayAmount(total);
        order.setCouponId(dto.getCouponId());
        order.setStatus(0);
        order.setOrderType(1);
        order.setReceiver(dto.getReceiver());
        order.setPhone(dto.getPhone());
        order.setAddress(dto.getAddress());
        order.setRemark(dto.getRemark());
        order.setCreateTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());

        // 事务消息链路：半消息发送成功后在 OrderTxListener 中执行本地事务
        boolean txCommitted = orderMqProducer.createOrderByTx(order, product, total, dto.getCouponId());
        if (!txCommitted) {
            // 降级：直接执行本地事务（核销优惠券 + 扣库存 + 写订单）
            orderLocalTxService.createOrder(new OrderCreateContext(order, product, total, dto.getCouponId()));
        }

        scheduleTimeout(order.getOrderNo());
        return order;
    }

    /**
     * 秒杀下单：由 SeckillService 在校验库存/限购后调用
     */
    public MallOrder createSeckillOrder(MallOrder order) {
        orderMapper.insert(order);
        scheduleTimeout(order.getOrderNo());
        return order;
    }

    /**
     * 支付订单
     */
    public void pay(Long id) {
        MallOrder order = detail(id);
        if (order.getStatus() != 0) {
            throw new BusinessException("当前订单状态不允许支付");
        }
        MallOrder update = new MallOrder();
        update.setId(id);
        update.setStatus(1);
        update.setPayTime(LocalDateTime.now());
        orderMapper.updateById(update);
        clearTimeout(order.getOrderNo());
        log.info("订单 {} 支付成功，实付 {}", order.getOrderNo(), order.getPayAmount());
    }

    /**
     * 手动关闭订单
     */
    public void close(Long id) {
        MallOrder order = detail(id);
        if (order.getStatus() != 0) {
            throw new BusinessException("只能关闭待支付订单");
        }
        doClose(order);
        clearTimeout(order.getOrderNo());
    }

    /**
     * 运营发货：已支付订单填写物流单号后置为「已发货」
     */
    public void ship(Long id, String trackingNo) {
        MallOrder order = detail(id);
        if (order.getStatus() == null || order.getStatus() != 1) {
            throw new BusinessException("只有已支付订单才能发货");
        }
        if (!StringUtils.hasText(trackingNo)) {
            throw new BusinessException("请填写物流单号");
        }
        MallOrder update = new MallOrder();
        update.setId(id);
        update.setStatus(4);
        update.setTrackingNo(trackingNo.trim());
        update.setShipTime(LocalDateTime.now());
        orderMapper.updateById(update);
        log.info("订单 {} 已发货，物流单号 {}", order.getOrderNo(), trackingNo);
    }

    /**
     * 会员确认收货：已发货 → 已完成
     */
    public void confirm(Long id, Long userId) {
        MallOrder order = getMyOrder(id, userId);
        if (order.getStatus() == null || order.getStatus() != 4) {
            throw new BusinessException("只有已发货订单才能确认收货");
        }
        MallOrder update = new MallOrder();
        update.setId(id);
        update.setStatus(3);
        update.setUpdateTime(LocalDateTime.now());
        orderMapper.updateById(update);
    }

    /**
     * 查询本人订单，校验归属，避免越权查看他人订单
     */
    public MallOrder getMyOrder(Long id, Long userId) {
        MallOrder order = detail(id);
        if (userId == null || !userId.equals(order.getUserId())) {
            throw new BusinessException(403, "无权操作该订单");
        }
        return order;
    }

    /**
     * 会员支付：先校验订单归属
     */
    public void payForMember(Long id, Long userId) {
        getMyOrder(id, userId);
        pay(id);
    }

    /**
     * 会员取消订单：先校验订单归属
     */
    public void cancelForMember(Long id, Long userId) {
        getMyOrder(id, userId);
        close(id);
    }

    /**
     * 会员订单分页：只查本人订单，分片键命中单库单表
     */
    public PageResult<MallOrder> pageMine(long pageNum, long pageSize, Integer status, Long userId) {
        return page(pageNum, pageSize, null, status, null, userId, null, null);
    }

    /**
     * 超时关单回调：由 RocketMQ 延迟消息 或 Redis 过期事件触发，方法内做状态幂等判断
     */
    public void handleTimeout(String orderNo) {
        MallOrder order = orderMapper.selectOne(new LambdaQueryWrapper<MallOrder>()
                .eq(MallOrder::getOrderNo, orderNo)
                .last("limit 1"));
        if (order == null) {
            return;
        }
        if (order.getStatus() == 0) {
            doClose(order);
            log.info("订单 {} 超时未支付，已自动关闭", orderNo);
        }
    }

    private void doClose(MallOrder order) {
        MallOrder update = new MallOrder();
        update.setId(order.getId());
        update.setStatus(2);
        update.setCloseTime(LocalDateTime.now());
        orderMapper.updateById(update);
    }

    /**
     * 订单超时关单调度
     * 默认投递 RocketMQ 延迟消息；MQ 不可用或策略为 redis 时，降级写入 Redis 超时 Key
     */
    private void scheduleTimeout(String orderNo) {
        if ("rocketmq".equalsIgnoreCase(orderProperties.getTimeoutStrategy())
                && orderMqProducer.sendTimeoutDelay(orderNo)) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(RedisKeys.ORDER_TIMEOUT + orderNo, orderNo,
                    orderProperties.getTimeoutMinutes(), TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("写入订单超时 Key 失败，orderNo={}", orderNo, e);
        }
    }

    private void clearTimeout(String orderNo) {
        try {
            redisTemplate.delete(RedisKeys.ORDER_TIMEOUT + orderNo);
        } catch (Exception e) {
            log.warn("清除订单超时 Key 失败，orderNo={}", orderNo, e);
        }
    }

    public String generateOrderNo(MallOrder order, String prefix) {
        return prefix + identifierGenerator.nextId(order);
    }

    private LocalDateTime parseStart(String date) {
        if (!StringUtils.hasText(date)) {
            return null;
        }
        try {
            return LocalDate.parse(date, DATE_FORMATTER).atStartOfDay();
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDateTime parseEnd(String date) {
        if (!StringUtils.hasText(date)) {
            return null;
        }
        try {
            return LocalDate.parse(date, DATE_FORMATTER).atTime(23, 59, 59);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 最近订单（仪表盘使用）
     */
    public List<MallOrder> listRecent(int limit) {
        Page<MallOrder> page = orderMapper.selectPage(new Page<>(1, limit),
                new LambdaQueryWrapper<MallOrder>().orderByDesc(MallOrder::getCreateTime));
        return page.getRecords();
    }
}
