package com.mall.module.dashboard.controller;

import com.mall.common.Result;
import com.mall.module.dashboard.service.DashboardService;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 首页仪表盘
 */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class DashboardController {

    private final DashboardService dashboardService;
    private final OrderService orderService;

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        return Result.ok(dashboardService.overview());
    }

    @GetMapping("/trend")
    public Result<List<Map<String, Object>>> trend() {
        return Result.ok(dashboardService.trend());
    }

    @GetMapping("/status-distribution")
    public Result<List<Map<String, Object>>> statusDistribution() {
        return Result.ok(dashboardService.statusDistribution());
    }

    @GetMapping("/top-products")
    public Result<List<Map<String, Object>>> topProducts() {
        return Result.ok(dashboardService.topProducts());
    }

    @GetMapping("/recent-orders")
    public Result<List<MallOrder>> recentOrders() {
        return Result.ok(orderService.listRecent(6));
    }

    /**
     * 聚合接口：首页一次请求获取全部数据，减少请求次数
     */
    @GetMapping("/all")
    public Result<Map<String, Object>> all() {
        Map<String, Object> data = new HashMap<>(8);
        data.put("overview", dashboardService.overview());
        data.put("trend", dashboardService.trend());
        data.put("statusDistribution", dashboardService.statusDistribution());
        data.put("topProducts", dashboardService.topProducts());
        data.put("recentOrders", orderService.listRecent(6));
        return Result.ok(data);
    }
}
