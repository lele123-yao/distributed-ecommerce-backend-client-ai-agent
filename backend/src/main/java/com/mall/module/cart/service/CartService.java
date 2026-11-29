package com.mall.module.cart.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mall.common.exception.BusinessException;
import com.mall.module.cart.entity.Cart;
import com.mall.module.cart.mapper.CartMapper;
import com.mall.module.cart.vo.CartItemVO;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 购物车业务：同一会员同一商品只保留一条记录，重复加购累加数量
 */
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartMapper cartMapper;
    private final ProductMapper productMapper;

    public List<CartItemVO> list(Long userId) {
        List<Cart> carts = cartMapper.selectList(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .orderByDesc(Cart::getId));
        if (carts.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> productIds = carts.stream().map(Cart::getProductId).toList();
        Map<Long, Product> productMap = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));

        List<CartItemVO> items = new ArrayList<>(carts.size());
        for (Cart cart : carts) {
            Product product = productMap.get(cart.getProductId());
            // 商品被删除时跳过该条目
            if (product == null) {
                continue;
            }
            CartItemVO vo = new CartItemVO();
            vo.setId(cart.getId());
            vo.setProductId(product.getId());
            vo.setProductName(product.getName());
            vo.setProductImage(product.getCover());
            vo.setPrice(product.getPrice());
            vo.setStock(product.getStock());
            vo.setStatus(product.getStatus());
            vo.setQuantity(cart.getQuantity());
            vo.setAmount(product.getPrice().multiply(BigDecimal.valueOf(cart.getQuantity())));
            items.add(vo);
        }
        return items;
    }

    public void add(Long userId, Long productId, Integer quantity) {
        int qty = quantity == null || quantity < 1 ? 1 : quantity;
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BusinessException("商品已下架");
        }
        Cart exist = cartMapper.selectOne(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .eq(Cart::getProductId, productId)
                .last("limit 1"));
        int target = (exist == null ? 0 : exist.getQuantity()) + qty;
        if (product.getStock() == null || product.getStock() < target) {
            throw new BusinessException("商品库存不足");
        }
        if (exist == null) {
            Cart cart = new Cart();
            cart.setUserId(userId);
            cart.setProductId(productId);
            cart.setQuantity(qty);
            cartMapper.insert(cart);
        } else {
            Cart update = new Cart();
            update.setId(exist.getId());
            update.setQuantity(target);
            cartMapper.updateById(update);
        }
    }

    public void updateQuantity(Long userId, Long id, Integer quantity) {
        Cart cart = requireOwned(userId, id);
        int qty = quantity == null || quantity < 1 ? 1 : quantity;
        Product product = productMapper.selectById(cart.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BusinessException("商品已下架");
        }
        if (product.getStock() == null || product.getStock() < qty) {
            throw new BusinessException("商品库存不足");
        }
        Cart update = new Cart();
        update.setId(id);
        update.setQuantity(qty);
        cartMapper.updateById(update);
    }

    public void remove(Long userId, Long id) {
        requireOwned(userId, id);
        cartMapper.deleteById(id);
    }

    public void clear(Long userId) {
        cartMapper.delete(new LambdaQueryWrapper<Cart>().eq(Cart::getUserId, userId));
    }

    /**
     * 结算成功后清除已下单的购物车条目
     */
    public void removeBatch(Long userId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        cartMapper.delete(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId)
                .in(Cart::getId, ids));
    }

    public Cart requireOwned(Long userId, Long id) {
        Cart cart = cartMapper.selectById(id);
        if (cart == null || !userId.equals(cart.getUserId())) {
            throw new BusinessException("购物车条目不存在");
        }
        return cart;
    }
}
