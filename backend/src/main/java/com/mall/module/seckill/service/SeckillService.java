package com.mall.module.seckill.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mall.common.PageResult;
import com.mall.common.constant.RedisKeys;
import com.mall.common.exception.BusinessException;
import com.mall.module.member.entity.Member;
import com.mall.module.member.mapper.MemberMapper;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.mapper.OrderMapper;
import com.mall.module.order.service.OrderService;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import com.mall.module.seckill.dto.SeckillBuyDTO;
import com.mall.module.seckill.entity.SeckillActivity;
import com.mall.module.seckill.mapper.SeckillMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 秒杀业务
 * 核心：用 Redisson 分布式锁串行化同一活动的下单请求，防止并发超卖
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SeckillService {

    private final SeckillMapper seckillMapper;
    private final ProductMapper productMapper;
    private final MemberMapper memberMapper;
    private final OrderMapper orderMapper;
    private final OrderService orderService;
    private final RedissonClient redissonClient;

    public PageResult<SeckillActivity> page(long pageNum, long pageSize, String title, Integer status) {
        Page<SeckillActivity> page = seckillMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<SeckillActivity>()
                        .like(StringUtils.hasText(title), SeckillActivity::getTitle, title)
                        .eq(status != null, SeckillActivity::getStatus, status)
                        .orderByDesc(SeckillActivity::getId));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    /**
     * 进行中的秒杀活动（用户端展示）
     */
    public List<SeckillActivity> listAvailable() {
        LocalDateTime now = LocalDateTime.now();
        return seckillMapper.selectList(new LambdaQueryWrapper<SeckillActivity>()
                .eq(SeckillActivity::getStatus, 1)
                .le(SeckillActivity::getStartTime, now)
                .ge(SeckillActivity::getEndTime, now)
                .orderByDesc(SeckillActivity::getId));
    }

    public void save(SeckillActivity activity) {
        fillProductSnapshot(activity);
        if (activity.getEndTime() != null && activity.getStartTime() != null
                && activity.getEndTime().isBefore(activity.getStartTime())) {
            throw new BusinessException("结束时间必须晚于开始时间");
        }
        activity.setSold(0);
        if (activity.getStatus() == null) {
            activity.setStatus(0);
        }
        if (activity.getLimitPerUser() == null) {
            activity.setLimitPerUser(1);
        }
        seckillMapper.insert(activity);
    }

    public void update(SeckillActivity activity) {
        if (activity.getId() == null) {
            throw new BusinessException("活动ID不能为空");
        }
        SeckillActivity exist = seckillMapper.selectById(activity.getId());
        if (exist == null) {
            throw new BusinessException("秒杀活动不存在");
        }
        if (activity.getStock() != null && exist.getSold() != null && activity.getStock() < exist.getSold()) {
            throw new BusinessException("秒杀库存不能小于已售数量");
        }
        fillProductSnapshot(activity);
        // 已售数量不允许通过编辑覆盖
        activity.setSold(null);
        seckillMapper.updateById(activity);
    }

    public void changeStatus(Long id, Integer status) {
        SeckillActivity activity = seckillMapper.selectById(id);
        if (activity == null) {
            throw new BusinessException("秒杀活动不存在");
        }
        SeckillActivity update = new SeckillActivity();
        update.setId(id);
        update.setStatus(status);
        seckillMapper.updateById(update);
    }

    public void delete(Long id) {
        seckillMapper.deleteById(id);
    }

    /**
     * 秒杀下单
     * 1. Redisson 分布式锁（活动维度）防止并发超卖
     * 2. 校验活动时间、限购
     * 3. 数据库原子扣减库存（UPDATE ... WHERE stock >= n）双保险
     * 4. 创建订单并写入 Redis 超时 Key
     */
    public MallOrder buy(Long activityId, SeckillBuyDTO dto) {
        return doBuy(activityId, dto.getMemberId(), dto.getQuantity(),
                dto.getReceiver(), dto.getPhone(), dto.getAddress());
    }

    /**
     * C 端会员抢购：会员ID取自登录态，收货信息取自收货地址
     */
    public MallOrder buyForMember(Long activityId, Long memberId, Integer quantity,
                                  String receiver, String phone, String address) {
        return doBuy(activityId, memberId, quantity, receiver, phone, address);
    }

    /**
     * 秒杀下单内核：后台模拟下单与 C 端真实抢购共用
     * 1. Redisson 分布式锁（活动维度）防止并发超卖
     * 2. 校验活动时间、限购
     * 3. 数据库原子扣减库存（UPDATE ... WHERE stock >= n）双保险
     * 4. 创建订单并写入 Redis 超时 Key
     */
    private MallOrder doBuy(Long activityId, Long memberId, Integer quantity,
                            String receiver, String phone, String address) {
        int qty = quantity == null ? 1 : quantity;
        RLock lock = redissonClient.getLock(RedisKeys.SECKILL_LOCK + activityId);
        boolean locked = false;
        try {
            locked = lock.tryLock(2, 10, TimeUnit.SECONDS);
            if (!locked) {
                throw new BusinessException("当前抢购人数过多，请稍后重试");
            }
            SeckillActivity activity = seckillMapper.selectById(activityId);
            if (activity == null) {
                throw new BusinessException("秒杀活动不存在");
            }
            LocalDateTime now = LocalDateTime.now();
            if (activity.getStatus() == null || activity.getStatus() != 1) {
                throw new BusinessException("活动未上架");
            }
            if (now.isBefore(activity.getStartTime())) {
                throw new BusinessException("活动尚未开始");
            }
            if (now.isAfter(activity.getEndTime())) {
                throw new BusinessException("活动已结束");
            }
            if (activity.getStock() == null || activity.getStock() < qty) {
                throw new BusinessException("商品已售罄");
            }

            // 限购校验：统计该会员在本场活动时间范围内已下单数量
            int limit = activity.getLimitPerUser() == null ? 1 : activity.getLimitPerUser();
            Integer bought = orderMapper.countSeckillQuantity(memberId, activity.getProductId(),
                    activity.getStartTime());
            if (bought != null && bought + qty > limit) {
                throw new BusinessException("每人限购 " + limit + " 件");
            }

            int rows = seckillMapper.deductStock(activityId, qty);
            if (rows == 0) {
                throw new BusinessException("商品已售罄");
            }

            Member member = memberMapper.selectById(memberId);
            if (member == null) {
                throw new BusinessException("会员不存在");
            }
            BigDecimal total = activity.getSeckillPrice().multiply(BigDecimal.valueOf(qty));
            MallOrder order = new MallOrder();
            order.setOrderNo(orderService.generateOrderNo(order, "S"));
            order.setUserId(memberId);
            order.setMemberNickname(member.getNickname());
            order.setProductId(activity.getProductId());
            order.setProductName(activity.getProductName());
            order.setProductImage(activity.getProductImage());
            order.setQuantity(qty);
            order.setUnitPrice(activity.getSeckillPrice());
            order.setTotalAmount(total);
            order.setDiscountAmount(BigDecimal.ZERO);
            order.setPayAmount(total);
            order.setStatus(0);
            order.setOrderType(2);
            order.setReceiver(receiver == null ? member.getNickname() : receiver);
            order.setPhone(phone == null ? member.getPhone() : phone);
            order.setAddress(address);
            order.setCreateTime(LocalDateTime.now());
            order.setUpdateTime(LocalDateTime.now());
            orderService.createSeckillOrder(order);
            log.info("秒杀成功：会员 {} 活动 {} 数量 {}", memberId, activityId, qty);
            return order;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("抢购被中断，请重试");
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 秒杀商品信息快照，避免运营重复填写
     */
    private void fillProductSnapshot(SeckillActivity activity) {
        if (activity.getProductId() == null) {
            return;
        }
        Product product = productMapper.selectById(activity.getProductId());
        if (product == null) {
            throw new BusinessException("秒杀商品不存在");
        }
        activity.setProductName(product.getName());
        activity.setProductImage(product.getCover());
        if (activity.getOriginalPrice() == null) {
            activity.setOriginalPrice(product.getPrice());
        }
    }
}
