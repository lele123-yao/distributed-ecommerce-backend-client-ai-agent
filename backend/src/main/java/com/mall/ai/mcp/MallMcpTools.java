package com.mall.ai.mcp;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import com.mall.module.seckill.entity.SeckillActivity;
import com.mall.module.seckill.mapper.SeckillMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * MCP Server 暴露的标准化工具（公开数据，无需用户身份）
 * <p>
 * 职责定位：
 * - MCP 工具 = 标准化、可被任意 MCP Client 发现的公开能力（商品搜索、详情、活动）；
 * - 需要用户身份的能力（查我的订单、我的优惠券）走直连 @Tool（MallTools），由 Agent 绑定 memberId。
 * <p>
 * 解耦价值：新增业务服务（如物流查询、积分查询）只需新增一个 @Tool 方法并注册为 ToolCallbackProvider，
 * MCP Client 自动发现，Agent 核心代码无需改动。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MallMcpTools {

    private final ProductMapper productMapper;
    private final SeckillMapper seckillMapper;
    private final ObjectMapper objectMapper;

    @Tool(description = "根据关键词搜索商城在售商品，返回商品列表")
    public String searchProducts(@ToolParam(description = "商品关键词") String keyword) {
        try {
            List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                    .like(StringUtils.hasText(keyword), Product::getName, keyword)
                    .eq(Product::getStatus, 1)
                    .orderByDesc(Product::getSales)
                    .last("limit 10"));
            List<Map<String, Object>> list = products.stream().map(p -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("productId", p.getId());
                m.put("name", p.getName());
                m.put("price", p.getPrice());
                m.put("stock", p.getStock());
                return m;
            }).collect(Collectors.toList());
            return objectMapper.writeValueAsString(Map.of("count", list.size(), "products", list));
        } catch (Exception e) {
            log.warn("MCP searchProducts 异常", e);
            return "{\"error\":\"商品搜索失败\"}";
        }
    }

    @Tool(description = "根据商品ID查询商品详情，包括价格、库存、描述")
    public String getProductDetail(@ToolParam(description = "商品ID") Long productId) {
        try {
            Product p = productMapper.selectById(productId);
            if (p == null) {
                return "{\"found\":false}";
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("found", true);
            m.put("productId", p.getId());
            m.put("name", p.getName());
            m.put("price", p.getPrice());
            m.put("stock", p.getStock());
            m.put("description", p.getDescription());
            return objectMapper.writeValueAsString(m);
        } catch (Exception e) {
            log.warn("MCP getProductDetail 异常", e);
            return "{\"error\":\"查询失败\"}";
        }
    }

    @Tool(description = "查询当前进行中的商城促销活动列表")
    public String getActivePromotions() {
        try {
            LocalDateTime now = LocalDateTime.now();
            List<SeckillActivity> list = seckillMapper.selectList(new LambdaQueryWrapper<SeckillActivity>()
                    .eq(SeckillActivity::getStatus, 1)
                    .le(SeckillActivity::getStartTime, now)
                    .ge(SeckillActivity::getEndTime, now)
                    .orderByDesc(SeckillActivity::getId));
            return objectMapper.writeValueAsString(Map.of("count", list.size(),
                    "activities", list.stream().map(s -> Map.of(
                            "activityId", s.getId(), "title", s.getTitle(),
                            "productId", s.getProductId(), "seckillPrice", s.getSeckillPrice()
                    )).collect(Collectors.toList())));
        } catch (Exception e) {
            log.warn("MCP getActivePromotions 异常", e);
            return "{\"error\":\"查询活动失败\"}";
        }
    }
}
