package com.mall.module.coupon.controller;

import com.mall.common.PageResult;
import com.mall.common.Result;
import com.mall.module.coupon.entity.Coupon;
import com.mall.module.coupon.entity.UserCoupon;
import com.mall.module.coupon.service.CouponService;
import com.mall.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 优惠券管理
 */
@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class CouponController {

    private final CouponService couponService;

    @GetMapping("/page")
    public Result<PageResult<Coupon>> page(@RequestParam(defaultValue = "1") long pageNum,
                                           @RequestParam(defaultValue = "10") long pageSize,
                                           @RequestParam(required = false) String name,
                                           @RequestParam(required = false) Integer status,
                                           @RequestParam(required = false) Integer type) {
        return Result.ok(couponService.page(pageNum, pageSize, name, status, type));
    }

    @GetMapping("/available")
    public Result<List<Coupon>> available() {
        return Result.ok(couponService.listAvailable());
    }

    @PostMapping
    public Result<Void> save(@Valid @RequestBody Coupon coupon) {
        couponService.save(coupon);
        return Result.ok("新增成功", null);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody Coupon coupon) {
        coupon.setId(id);
        couponService.update(coupon);
        return Result.ok("修改成功", null);
    }

    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        couponService.changeStatus(id, status);
        return Result.ok(status == 1 ? "上架成功" : "下架成功", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        couponService.delete(id);
        return Result.ok("删除成功", null);
    }

    /**
     * 领取优惠券（memberId 不传时默认使用当前登录用户ID）
     */
    @PostMapping("/{id}/receive")
    public Result<UserCoupon> receive(@PathVariable Long id,
                                      @RequestParam(required = false) Long memberId) {
        Long target = memberId != null ? memberId : SecurityUtils.getUserId();
        return Result.ok("领取成功", couponService.receive(id, target));
    }

    @GetMapping("/user/page")
    public Result<PageResult<UserCoupon>> pageUserCoupons(@RequestParam(defaultValue = "1") long pageNum,
                                                          @RequestParam(defaultValue = "10") long pageSize,
                                                          @RequestParam(required = false) Long memberId,
                                                          @RequestParam(required = false) Integer status) {
        return Result.ok(couponService.pageUserCoupons(pageNum, pageSize, memberId, status));
    }
}
