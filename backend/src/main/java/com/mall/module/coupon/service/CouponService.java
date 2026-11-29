package com.mall.module.coupon.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mall.aspect.RepeatSubmit;
import com.mall.common.PageResult;
import com.mall.common.exception.BusinessException;
import com.mall.module.coupon.entity.Coupon;
import com.mall.module.coupon.entity.UserCoupon;
import com.mall.module.coupon.mapper.CouponMapper;
import com.mall.module.coupon.mapper.UserCouponMapper;
import com.mall.module.member.entity.Member;
import com.mall.module.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 优惠券业务
 * 后台：新增、编辑、上架、下架
 * 用户端：领取（Redisson 防重锁 + 数据库原子扣减双重保障）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final MemberMapper memberMapper;

    public PageResult<Coupon> page(long pageNum, long pageSize, String name, Integer status, Integer type) {
        Page<Coupon> page = couponMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Coupon>()
                        .like(StringUtils.hasText(name), Coupon::getName, name)
                        .eq(status != null, Coupon::getStatus, status)
                        .eq(type != null, Coupon::getType, type)
                        .orderByDesc(Coupon::getId));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    /**
     * 可领取的优惠券列表（活动进行中、有剩余库存）
     */
    public List<Coupon> listAvailable() {
        LocalDateTime now = LocalDateTime.now();
        return couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getStatus, 1)
                .le(Coupon::getStartTime, now)
                .ge(Coupon::getEndTime, now)
                .apply("received < total")
                .orderByDesc(Coupon::getId));
    }

    /**
     * C 端会员可领取的优惠券：上架中 + 时间有效 + 有库存，且（全员券 或 指定给该会员）
     */
    public List<Coupon> listAvailableForMember(Long memberId) {
        LocalDateTime now = LocalDateTime.now();
        return couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getStatus, 1)
                .le(Coupon::getStartTime, now)
                .ge(Coupon::getEndTime, now)
                .apply("received < total")
                .and(w -> w.eq(Coupon::getTargetType, 0)
                        .or().isNull(Coupon::getTargetType)
                        .or().apply("FIND_IN_SET({0}, target_member_ids) > 0", memberId))
                .orderByDesc(Coupon::getId));
    }

    /**
     * 校验优惠券是否面向该会员发放
     */
    public boolean isTargetMember(Coupon coupon, Long memberId) {
        if (coupon.getTargetType() == null || coupon.getTargetType() != 1) {
            return true;
        }
        if (!StringUtils.hasText(coupon.getTargetMemberIds()) || memberId == null) {
            return false;
        }
        for (String id : coupon.getTargetMemberIds().split(",")) {
            if (id.trim().equals(String.valueOf(memberId))) {
                return true;
            }
        }
        return false;
    }

    public void save(Coupon coupon) {
        if (coupon.getStartTime() != null && coupon.getEndTime() != null
                && coupon.getEndTime().isBefore(coupon.getStartTime())) {
            throw new BusinessException("结束时间必须晚于开始时间");
        }
        coupon.setReceived(0);
        if (coupon.getStatus() == null) {
            coupon.setStatus(0);
        }
        if (coupon.getPerLimit() == null) {
            coupon.setPerLimit(1);
        }
        if (coupon.getType() == null) {
            coupon.setType(1);
        }
        if (coupon.getTargetType() == null) {
            coupon.setTargetType(0);
        }
        couponMapper.insert(coupon);
    }

    public void update(Coupon coupon) {
        if (coupon.getId() == null) {
            throw new BusinessException("优惠券ID不能为空");
        }
        Coupon exist = couponMapper.selectById(coupon.getId());
        if (exist == null) {
            throw new BusinessException("优惠券不存在");
        }
        couponMapper.updateById(coupon);
    }

    /**
     * 上架 / 下架
     */
    public void changeStatus(Long id, Integer status) {
        Coupon coupon = couponMapper.selectById(id);
        if (coupon == null) {
            throw new BusinessException("优惠券不存在");
        }
        Coupon update = new Coupon();
        update.setId(id);
        update.setStatus(status);
        couponMapper.updateById(update);
    }

    public void delete(Long id) {
        couponMapper.deleteById(id);
    }

    /**
     * 用户领取优惠券
     * 1. @RepeatSubmit 使用 Redisson 锁防止重复点击/重复提交
     * 2. 校验每人限领
     * 3. UPDATE ... WHERE received < total 原子扣减，防止超发
     */
    @RepeatSubmit(seconds = 3, message = "请勿重复领取")
    @Transactional(rollbackFor = Exception.class)
    public UserCoupon receive(Long couponId, Long memberId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BusinessException("优惠券不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getStatus() == null || coupon.getStatus() != 1) {
            throw new BusinessException("优惠券未上架，无法领取");
        }
        if (coupon.getStartTime() != null && now.isBefore(coupon.getStartTime())) {
            throw new BusinessException("活动尚未开始");
        }
        if (coupon.getEndTime() != null && now.isAfter(coupon.getEndTime())) {
            throw new BusinessException("活动已结束");
        }
        // 指定会员券：不在名单内的会员不可领取
        if (!isTargetMember(coupon, memberId)) {
            throw new BusinessException("该优惠券仅限指定会员领取");
        }

        long received = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getCouponId, couponId)
                .eq(UserCoupon::getMemberId, memberId));
        int perLimit = coupon.getPerLimit() == null ? 1 : coupon.getPerLimit();
        if (received >= perLimit) {
            throw new BusinessException("每人限领 " + perLimit + " 张，您已领取");
        }

        int rows = couponMapper.increaseReceived(couponId);
        if (rows == 0) {
            throw new BusinessException("优惠券已被抢光");
        }

        UserCoupon record = new UserCoupon();
        record.setCouponId(couponId);
        record.setMemberId(memberId);
        record.setCouponName(coupon.getName());
        record.setAmount(coupon.getAmount());
        record.setThreshold(coupon.getThreshold());
        record.setStatus(0);
        record.setReceiveTime(now);
        userCouponMapper.insert(record);
        log.info("会员 {} 领取优惠券 {} 成功", memberId, couponId);
        return record;
    }

    public PageResult<UserCoupon> pageUserCoupons(long pageNum, long pageSize, Long memberId, Integer status) {
        Page<UserCoupon> page = userCouponMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<UserCoupon>()
                        .eq(memberId != null, UserCoupon::getMemberId, memberId)
                        .eq(status != null, UserCoupon::getStatus, status)
                        .orderByDesc(UserCoupon::getId));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    /**
     * 我的优惠券（未使用在前）
     */
    public List<UserCoupon> listMyCoupons(Long memberId) {
        return userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getMemberId, memberId)
                .orderByAsc(UserCoupon::getStatus)
                .orderByDesc(UserCoupon::getId));
    }

    /**
     * 结算页可用优惠券：未使用且满足门槛
     */
    public List<UserCoupon> listUsable(Long memberId, BigDecimal amount) {
        return userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getMemberId, memberId)
                .eq(UserCoupon::getStatus, 0)
                .le(UserCoupon::getThreshold, amount == null ? BigDecimal.ZERO : amount)
                .orderByDesc(UserCoupon::getAmount));
    }

    /**
     * 会员下拉列表（用户端领取时选择会员）
     */
    public List<Member> memberOptions() {
        return memberMapper.selectList(new LambdaQueryWrapper<Member>()
                .eq(Member::getStatus, 1)
                .orderByAsc(Member::getId)
                .last("limit 50"));
    }
}
