package com.mall.module.seckill.controller;

import com.mall.common.PageResult;
import com.mall.common.Result;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.seckill.dto.SeckillBuyDTO;
import com.mall.module.seckill.entity.SeckillActivity;
import com.mall.module.seckill.service.SeckillService;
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
 * 秒杀活动管理 + 秒杀下单
 */
@RestController
@RequestMapping("/api/seckill")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class SeckillController {

    private final SeckillService seckillService;

    @GetMapping("/page")
    public Result<PageResult<SeckillActivity>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                     @RequestParam(defaultValue = "10") long pageSize,
                                                     @RequestParam(required = false) String title,
                                                     @RequestParam(required = false) Integer status) {
        return Result.ok(seckillService.page(pageNum, pageSize, title, status));
    }

    @GetMapping("/available")
    public Result<List<SeckillActivity>> available() {
        return Result.ok(seckillService.listAvailable());
    }

    @PostMapping
    public Result<Void> save(@Valid @RequestBody SeckillActivity activity) {
        seckillService.save(activity);
        return Result.ok("新增成功", null);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SeckillActivity activity) {
        activity.setId(id);
        seckillService.update(activity);
        return Result.ok("修改成功", null);
    }

    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        seckillService.changeStatus(id, status);
        return Result.ok(status == 1 ? "上架成功" : "下架成功", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        seckillService.delete(id);
        return Result.ok("删除成功", null);
    }

    /**
     * 参与秒杀下单
     */
    @PostMapping("/{id}/buy")
    public Result<MallOrder> buy(@PathVariable Long id, @Valid @RequestBody SeckillBuyDTO dto) {
        return Result.ok("抢购成功", seckillService.buy(id, dto));
    }
}
