package com.mall.module.order.service;

import com.mall.common.exception.BusinessException;
import com.mall.module.cart.entity.Cart;
import com.mall.module.cart.service.CartService;
import com.mall.module.member.entity.MemberAddress;
import com.mall.module.member.service.MemberAddressService;
import com.mall.module.order.dto.MallOrderCreateDTO;
import com.mall.module.order.dto.OrderCreateDTO;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * C 端下单编排：
 * 1. 从收货地址解析收货人信息，运营商无需再手填；
 * 2. 立即购买 / 购物车结算统一转换为平台既有下单流程（含优惠券核销、扣库存、事务消息）；
 * 3. 结算成功后清除已下单的购物车条目。
 */
@Service
@RequiredArgsConstructor
public class MallOrderService {

    private final OrderService orderService;
    private final CartService cartService;
    private final MemberAddressService memberAddressService;
    private final ProductMapper productMapper;

    /**
     * 一行订单：商品 + 数量
     */
    private record OrderLine(Long productId, Integer quantity) {
    }

    public List<MallOrder> create(MallOrderCreateDTO dto, Long memberId) {
        // 1. 收货地址必须属于当前会员
        MemberAddress address = memberAddressService.get(dto.getAddressId(), memberId);

        // 2. 解析下单行
        List<OrderLine> lines = new ArrayList<>();
        List<Long> cartIds = dto.getCartIds();
        if (cartIds != null && !cartIds.isEmpty()) {
            for (Long cartId : cartIds) {
                Cart cart = cartService.requireOwned(memberId, cartId);
                lines.add(new OrderLine(cart.getProductId(), cart.getQuantity()));
            }
        } else {
            if (dto.getProductId() == null) {
                throw new BusinessException("请选择要购买的商品");
            }
            lines.add(new OrderLine(dto.getProductId(), dto.getQuantity() == null ? 1 : dto.getQuantity()));
        }

        // 3. 优惠券作用于金额最高的一行，并排到第一位，避免部分下单成功
        int couponLine = -1;
        if (dto.getCouponId() != null) {
            BigDecimal max = BigDecimal.ZERO;
            for (int i = 0; i < lines.size(); i++) {
                Product product = productMapper.selectById(lines.get(i).productId());
                if (product == null) {
                    continue;
                }
                BigDecimal total = product.getPrice().multiply(BigDecimal.valueOf(lines.get(i).quantity()));
                if (total.compareTo(max) > 0) {
                    max = total;
                    couponLine = i;
                }
            }
            if (couponLine > 0) {
                OrderLine first = lines.get(0);
                lines.set(0, lines.get(couponLine));
                lines.set(couponLine, first);
                couponLine = 0;
            }
        }

        // 4. 逐行下单（复用平台下单流程）
        String fullAddress = address.fullAddress();
        List<MallOrder> orders = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            OrderLine line = lines.get(i);
            OrderCreateDTO createDTO = new OrderCreateDTO();
            createDTO.setMemberId(memberId);
            createDTO.setProductId(line.productId());
            createDTO.setQuantity(line.quantity());
            createDTO.setCouponId(i == couponLine ? dto.getCouponId() : null);
            createDTO.setReceiver(address.getReceiver());
            createDTO.setPhone(address.getPhone());
            createDTO.setAddress(fullAddress);
            createDTO.setRemark(dto.getRemark());
            orders.add(orderService.create(createDTO));
        }

        // 5. 清除已结算的购物车条目
        if (cartIds != null && !cartIds.isEmpty()) {
            cartService.removeBatch(memberId, cartIds);
        }
        return orders;
    }
}
