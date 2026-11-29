package com.mall.module.order.controller;

import com.mall.common.PageResult;
import com.mall.common.Result;
import com.mall.module.order.dto.OrderCreateDTO;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.service.OrderService;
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

/**
 * 订单管理
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class OrderController {

    private final OrderService orderService;

    @GetMapping("/page")
    public Result<PageResult<MallOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                              @RequestParam(defaultValue = "10") long pageSize,
                                              @RequestParam(required = false) String orderNo,
                                              @RequestParam(required = false) Integer status,
                                              @RequestParam(required = false) Integer orderType,
                                              @RequestParam(required = false) Long userId,
                                              @RequestParam(required = false) String startDate,
                                              @RequestParam(required = false) String endDate) {
        return Result.ok(orderService.page(pageNum, pageSize, orderNo, status, orderType, userId,
                startDate, endDate));
    }

    @GetMapping("/{id}")
    public Result<MallOrder> detail(@PathVariable Long id) {
        return Result.ok(orderService.detail(id));
    }

    @PostMapping
    public Result<MallOrder> create(@Valid @RequestBody OrderCreateDTO dto) {
        return Result.ok("下单成功", orderService.create(dto));
    }

    @PutMapping("/{id}/pay")
    public Result<Void> pay(@PathVariable Long id) {
        orderService.pay(id);
        return Result.ok("支付成功", null);
    }

    @PutMapping("/{id}/close")
    public Result<Void> close(@PathVariable Long id) {
        orderService.close(id);
        return Result.ok("订单已关闭", null);
    }

    /**
     * 运营发货：填写物流单号
     */
    @PutMapping("/{id}/ship")
    public Result<Void> ship(@PathVariable Long id, @RequestParam String trackingNo) {
        orderService.ship(id, trackingNo);
        return Result.ok("发货成功", null);
    }
}
