package com.mall.module.order.controller;

import com.mall.common.PageResult;
import com.mall.common.Result;
import com.mall.module.order.dto.MallOrderCreateDTO;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.service.MallOrderService;
import com.mall.module.order.service.OrderService;
import com.mall.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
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
 * C 端我的订单
 */
@RestController
@RequestMapping("/api/mall/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
public class MallOrderController {

    private final MallOrderService mallOrderService;
    private final OrderService orderService;

    /**
     * 提交订单（立即购买或购物车结算），返回本单生成的订单列表
     */
    @PostMapping
    public Result<List<MallOrder>> create(@Valid @RequestBody MallOrderCreateDTO dto) {
        return Result.ok("下单成功", mallOrderService.create(dto, SecurityUtils.getMemberId()));
    }

    @GetMapping("/page")
    public Result<PageResult<MallOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                              @RequestParam(defaultValue = "10") long pageSize,
                                              @RequestParam(required = false) Integer status) {
        return Result.ok(orderService.pageMine(pageNum, pageSize, status, SecurityUtils.getMemberId()));
    }

    @GetMapping("/{id}")
    public Result<MallOrder> detail(@PathVariable Long id) {
        return Result.ok(orderService.getMyOrder(id, SecurityUtils.getMemberId()));
    }

    @PutMapping("/{id}/pay")
    public Result<Void> pay(@PathVariable Long id) {
        orderService.payForMember(id, SecurityUtils.getMemberId());
        return Result.ok("支付成功", null);
    }

    @PutMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id) {
        orderService.confirm(id, SecurityUtils.getMemberId());
        return Result.ok("已确认收货", null);
    }

    @PutMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancelForMember(id, SecurityUtils.getMemberId());
        return Result.ok("订单已取消", null);
    }
}
