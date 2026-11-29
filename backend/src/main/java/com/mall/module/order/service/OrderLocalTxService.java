package com.mall.module.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mall.common.exception.BusinessException;
import com.mall.module.coupon.entity.Coupon;
import com.mall.module.coupon.entity.UserCoupon;
import com.mall.module.coupon.mapper.CouponMapper;
import com.mall.module.coupon.mapper.UserCouponMapper;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.mapper.OrderMapper;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单本地事务服务
 * 单独抽出的原因：RocketMQ 事务消息的 executeLocalTransaction 回调必须在一个
 * 带 @Transactional 的独立 Bean 方法中执行，才能保证「本地事务」与「半消息」一致性
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderLocalTxService {

    private final OrderMapper orderMapper;
    private final ProductMapper productMapper;
    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;

    /**
     * 本地事务：核销优惠券 + 原子扣减库存 + 写入订单
     * 任一步骤失败都会回滚，事务消息随 ROLLBACK 被丢弃
     */
    @Transactional(rollbackFor = Exception.class)
    public MallOrder createOrder(OrderCreateContext context) {
        MallOrder order = context.getOrder();
        Product product = context.getProduct();
        BigDecimal total = context.getTotalAmount();
        int quantity = order.getQuantity();

        BigDecimal discount = BigDecimal.ZERO;
        if (context.getCouponId() != null) {
            discount = useCoupon(context.getCouponId(), order.getUserId(), total);
        }
        order.setDiscountAmount(discount);
        order.setPayAmount(total.subtract(discount).max(BigDecimal.ZERO));

        // 原子扣减库存：UPDATE ... SET stock = stock - n WHERE id = ? AND stock >= n，避免并发超卖
        int rows = productMapper.update(null, new LambdaUpdateWrapper<Product>()
                .setSql("stock = stock - " + quantity)
                .setSql("sales = sales + " + quantity)
                .eq(Product::getId, product.getId())
                .ge(Product::getStock, quantity));
        if (rows == 0) {
            throw new BusinessException("商品库存不足");
        }

        order.setUpdateTime(LocalDateTime.now());
        // 分片键 user_id 已写入，ShardingSphere 据此路由到对应库表
        orderMapper.insert(order);
        return order;
    }

    /**
     * 使用优惠券：校验归属、门槛、状态，并标记为已使用
     */
    private BigDecimal useCoupon(Long couponId, Long memberId, BigDecimal total) {
        UserCoupon userCoupon = userCouponMapper.selectOne(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getCouponId, couponId)
                .eq(UserCoupon::getMemberId, memberId)
                .eq(UserCoupon::getStatus, 0)
                .last("limit 1"));
        if (userCoupon == null) {
            throw new BusinessException("未找到可用的优惠券");
        }
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BusinessException("优惠券不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getEndTime() != null && now.isAfter(coupon.getEndTime())) {
            throw new BusinessException("优惠券已过期");
        }
        BigDecimal threshold = coupon.getThreshold() == null ? BigDecimal.ZERO : coupon.getThreshold();
        if (total.compareTo(threshold) < 0) {
            throw new BusinessException("订单金额未达到优惠券使用门槛");
        }
        BigDecimal discount;
        if (coupon.getType() != null && coupon.getType() == 2 && coupon.getDiscount() != null) {
            // 折扣券：优惠金额 = 总价 * (1 - 折扣率)
            discount = total.multiply(BigDecimal.ONE.subtract(coupon.getDiscount()))
                    .setScale(2, java.math.RoundingMode.HALF_UP);
        } else {
            discount = coupon.getAmount() == null ? BigDecimal.ZERO : coupon.getAmount();
        }

        userCoupon.setStatus(1);
        userCoupon.setUseTime(now);
        userCouponMapper.updateById(userCoupon);
        return discount.min(total);
    }
}
