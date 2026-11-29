package com.mall.module.coupon.controller;

import com.mall.common.Result;
import com.mall.module.coupon.entity.Coupon;
import com.mall.module.coupon.entity.UserCoupon;
import com.mall.module.coupon.service.CouponService;
import com.mall.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * C 端优惠券：领券中心 + 我的券
 */
@RestController
@RequestMapping("/api/mall/coupons")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
public class MallCouponController {

    private final CouponService couponService;

    /**
     * 当前会员可领取的优惠券（含全员券与定向券）
     */
    @GetMapping("/available")
    public Result<List<Coupon>> available() {
        return Result.ok(couponService.listAvailableForMember(SecurityUtils.getMemberId()));
    }

    @PostMapping("/{id}/receive")
    public Result<UserCoupon> receive(@PathVariable Long id) {
        return Result.ok("领取成功", couponService.receive(id, SecurityUtils.getMemberId()));
    }

    @GetMapping("/mine")
    public Result<List<UserCoupon>> mine() {
        return Result.ok(couponService.listMyCoupons(SecurityUtils.getMemberId()));
    }

    /**
     * 结算页可用优惠券，amount 为订单金额
     */
    @GetMapping("/usable")
    public Result<List<UserCoupon>> usable(@RequestParam(required = false) BigDecimal amount) {
        return Result.ok(couponService.listUsable(SecurityUtils.getMemberId(), amount));
    }
}
