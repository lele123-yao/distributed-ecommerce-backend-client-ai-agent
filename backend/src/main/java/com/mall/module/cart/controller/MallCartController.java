package com.mall.module.cart.controller;

import com.mall.common.Result;
import com.mall.module.cart.service.CartService;
import com.mall.module.cart.vo.CartItemVO;
import com.mall.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * C 端购物车
 */
@RestController
@RequestMapping("/api/mall/cart")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
public class MallCartController {

    private final CartService cartService;

    @GetMapping("/list")
    public Result<List<CartItemVO>> list() {
        return Result.ok(cartService.list(SecurityUtils.getMemberId()));
    }

    @PostMapping("/add")
    public Result<Void> add(@RequestParam Long productId,
                            @RequestParam(defaultValue = "1") Integer quantity) {
        cartService.add(SecurityUtils.getMemberId(), productId, quantity);
        return Result.ok("已加入购物车", null);
    }

    @PutMapping("/{id}")
    public Result<Void> updateQuantity(@PathVariable Long id,
                                       @RequestParam Integer quantity) {
        cartService.updateQuantity(SecurityUtils.getMemberId(), id, quantity);
        return Result.ok();
    }

    @DeleteMapping("/clear")
    public Result<Void> clear() {
        cartService.clear(SecurityUtils.getMemberId());
        return Result.ok("购物车已清空", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        cartService.remove(SecurityUtils.getMemberId(), id);
        return Result.ok("已移出购物车", null);
    }
}
