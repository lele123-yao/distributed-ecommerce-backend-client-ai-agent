package com.mall.ai.tool;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mall.ai.rag.HybridRetrievalService;
import com.mall.ai.rag.RetrievalHit;
import com.mall.common.PageResult;
import com.mall.module.coupon.entity.Coupon;
import com.mall.module.coupon.service.CouponService;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.service.OrderService;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import com.mall.module.seckill.entity.SeckillActivity;
import com.mall.module.seckill.mapper.SeckillMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 商城业务工具集（Function Calling）
 * <p>
 * 设计要点：
 * 1. 用 Spring AI @Tool 注解描述方法与参数，大模型自主判断调用时机；
 * 2. memberId 以实例字段注入（每次请求新建实例），不出现在工具签名里，
 *    避免大模型伪造他人 ID 越权查单；
 * 3. 工具直连商城原有 Service / Mapper（商品、订单、优惠券、秒杀），返回 JSON 字符串，
 *    由大模型组织成自然语言回答；
 * 4. 每个工具都 try-catch，工具异常不中断对话，返回友好提示让大模型降级回答。
 * <p>
 * 注意：本类不加 @Component，由 ShoppingAgentService 按请求构造（绑定 memberId），
 * 再注册到本次 ChatClient，保证线程安全与用户隔离。
 */
@Slf4j
public class MallTools {

    private final Long memberId;
    private final ProductMapper productMapper;
    private final SeckillMapper seckillMapper;
    private final CouponService couponService;
    private final OrderService orderService;
    private final HybridRetrievalService retrievalService;
    private final ObjectMapper objectMapper;
    /** 当前用户自己的 API Key，售后规则检索时用于 Embedding（BYOK） */
    private final String apiKey;

    public MallTools(Long memberId, ProductMapper productMapper, SeckillMapper seckillMapper,
                     CouponService couponService, OrderService orderService,
                     HybridRetrievalService retrievalService, ObjectMapper objectMapper, String apiKey) {
        this.memberId = memberId;
        this.productMapper = productMapper;
        this.seckillMapper = seckillMapper;
        this.couponService = couponService;
        this.orderService = orderService;
        this.retrievalService = retrievalService;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
    }

    /**
     * 工具1：查询商品库存
     */
    @Tool(description = "查询指定商品的当前实时库存数量，参数为商品ID")
    public String queryStock(@ToolParam(description = "商品ID，例如 1001") Long productId) {
        try {
            Product p = productMapper.selectById(productId);
            if (p == null) {
                return json("found", false, "msg", "商品不存在");
            }
            return json("found", true, "productId", p.getId(), "name", p.getName(),
                    "stock", p.getStock(), "status", p.getStatus() == 1 ? "在售" : "已下架");
        } catch (Exception e) {
            return toolError("查询库存失败", e);
        }
    }

    /**
     * 工具2：查询商品实时价格
     */
    @Tool(description = "查询指定商品的当前售价，参数为商品ID")
    public String queryPrice(@ToolParam(description = "商品ID，例如 1001") Long productId) {
        try {
            Product p = productMapper.selectById(productId);
            if (p == null) {
                return json("found", false, "msg", "商品不存在");
            }
            return json("found", true, "productId", p.getId(), "name", p.getName(),
                    "price", p.getPrice(), "sales", p.getSales());
        } catch (Exception e) {
            return toolError("查询价格失败", e);
        }
    }

    /**
     * 工具3：查询商品的活动优惠（秒杀价 + 可领优惠券）
     */
    @Tool(description = "查询指定商品当前参与的优惠活动，包括秒杀活动和可领取的优惠券")
    public String queryPromotion(@ToolParam(description = "商品ID，例如 1001") Long productId) {
        try {
            Map<String, Object> result = new LinkedHashMap<>();
            Product p = productMapper.selectById(productId);
            if (p != null) {
                result.put("originalPrice", p.getPrice());
            }
            // 秒杀活动
            LocalDateTime now = LocalDateTime.now();
            List<SeckillActivity> seckills = seckillMapper.selectList(new LambdaQueryWrapper<SeckillActivity>()
                    .eq(SeckillActivity::getProductId, productId)
                    .eq(SeckillActivity::getStatus, 1)
                    .le(SeckillActivity::getStartTime, now)
                    .ge(SeckillActivity::getEndTime, now));
            result.put("seckill", seckills.stream().map(s -> Map.of(
                    "activityId", s.getId(), "title", s.getTitle(),
                    "seckillPrice", s.getSeckillPrice(), "stock", s.getStock()
            )).collect(Collectors.toList()));
            // 该会员可领优惠券
            if (memberId != null) {
                List<Coupon> coupons = couponService.listAvailableForMember(memberId);
                result.put("coupons", coupons.stream().map(c -> Map.of(
                        "couponId", c.getId(), "name", c.getName(),
                        "amount", c.getAmount(), "threshold", c.getThreshold()
                )).collect(Collectors.toList()));
            }
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            return toolError("查询优惠失败", e);
        }
    }

    /**
     * 工具4：商品比价——按关键词搜索多个商品，返回价格从低到高的对比列表
     */
    @Tool(description = "根据关键词搜索商品并返回价格对比列表，用于比价。参数为商品关键词")
    public String comparePrice(@ToolParam(description = "商品关键词，例如 手机、耳机") String keyword) {
        try {
            if (!StringUtils.hasText(keyword)) {
                return json("msg", "请提供商品关键词");
            }
            List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                    .like(Product::getName, keyword)
                    .eq(Product::getStatus, 1)
                    .orderByAsc(Product::getPrice)
                    .last("limit 10"));
            List<Map<String, Object>> list = products.stream().map(p -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("productId", p.getId());
                m.put("name", p.getName());
                m.put("price", p.getPrice());
                m.put("stock", p.getStock());
                return m;
            }).collect(Collectors.toList());
            return json("keyword", keyword, "count", list.size(), "products", list);
        } catch (Exception e) {
            return toolError("比价失败", e);
        }
    }

    /**
     * 工具5：查询当前登录用户的订单（memberId 从实例字段取，防越权）
     */
    @Tool(description = "查询当前登录用户的最近订单，无需传用户ID，自动查询本人订单")
    public String queryMyOrders() {
        try {
            if (memberId == null) {
                return json("msg", "请先登录后再查询订单");
            }
            PageResult<MallOrder> page = orderService.pageMine(1, 10, null, memberId);
            List<Map<String, Object>> list = page.getRecords().stream().map(o -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("orderNo", o.getOrderNo());
                m.put("productName", o.getProductName());
                m.put("quantity", o.getQuantity());
                m.put("payAmount", o.getPayAmount());
                m.put("status", orderStatusText(o.getStatus()));
                m.put("createTime", o.getCreateTime());
                return m;
            }).collect(Collectors.toList());
            return json("count", list.size(), "orders", list);
        } catch (Exception e) {
            return toolError("查询订单失败", e);
        }
    }

    /**
     * 工具6：查询售后政策——走 RAG 检索最新规则文档，保证回答有时效性
     */
    @Tool(description = "查询商城售后政策，例如退换货规则、保修政策、退款流程等")
    public String queryAfterSalePolicy(@ToolParam(description = "售后问题关键词，例如 退换货、退款、保修") String question) {
        try {
            String q = StringUtils.hasText(question) ? question : "售后政策 退换货 退款 保修";
            List<RetrievalHit> hits = retrievalService.retrieve(q + " 售后规则 退换货 退款", apiKey);
            if (hits.isEmpty()) {
                return json("msg", "暂未检索到相关售后规则，建议联系人工客服");
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < hits.size(); i++) {
                RetrievalHit h = hits.get(i);
                sb.append("[").append(i + 1).append("] 来源:").append(h.getTitle())
                        .append("(编号").append(h.getDocCode()).append(")\n").append(h.getContent()).append("\n\n");
            }
            return sb.toString();
        } catch (Exception e) {
            return toolError("查询售后政策失败", e);
        }
    }

    // ==================== 辅助方法 ====================

    private String orderStatusText(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 0 -> "待支付";
            case 1 -> "已支付待发货";
            case 2 -> "已关闭";
            case 3 -> "已完成";
            case 4 -> "已发货";
            default -> "状态" + status;
        };
    }

    /** 把 kv 转成 JSON 字符串返回给大模型 */
    private String json(Object... kv) {
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            for (int i = 0; i + 1 < kv.length; i += 2) {
                map.put(String.valueOf(kv[i]), kv[i + 1]);
            }
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String toolError(String msg, Exception e) {
        log.warn("AI 工具调用异常：{}", msg, e);
        Map<String, Object> m = new HashMap<>();
        m.put("error", msg);
        return json("error", msg);
    }
}
