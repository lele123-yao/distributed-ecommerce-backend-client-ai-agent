package com.mall.module.dashboard.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mall.module.coupon.entity.Coupon;
import com.mall.module.coupon.mapper.CouponMapper;
import com.mall.module.member.mapper.MemberMapper;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.order.mapper.OrderMapper;
import com.mall.module.product.mapper.ProductMapper;
import com.mall.module.seckill.entity.SeckillActivity;
import com.mall.module.seckill.mapper.SeckillMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 仪表盘统计
 * 说明：订单表分库分表后，跨分片的复杂聚合在应用层完成，避免数据库聚合结果不确定
 */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.ofPattern("MM-dd");

    private final ProductMapper productMapper;
    private final MemberMapper memberMapper;
    private final CouponMapper couponMapper;
    private final SeckillMapper seckillMapper;
    private final OrderMapper orderMapper;

    public Map<String, Object> overview() {
        Map<String, Object> data = new HashMap<>(8);
        data.put("productCount", productMapper.selectCount(null));
        data.put("memberCount", memberMapper.selectCount(null));
        data.put("couponCount", couponMapper.selectCount(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getStatus, 1)));
        data.put("seckillCount", seckillMapper.selectCount(new LambdaQueryWrapper<SeckillActivity>()
                .eq(SeckillActivity::getStatus, 1)));
        data.put("orderCount", orderMapper.selectCount(null));

        BigDecimal paidAmount = orderMapper.sumPaidAmount();
        data.put("paidAmount", paidAmount == null ? BigDecimal.ZERO : paidAmount);

        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        List<MallOrder> todayOrders = orderMapper.selectList(new LambdaQueryWrapper<MallOrder>()
                .ge(MallOrder::getCreateTime, todayStart));
        data.put("todayOrderCount", (long) todayOrders.size());
        BigDecimal todayAmount = todayOrders.stream()
                .filter(o -> o.getStatus() != null && (o.getStatus() == 1 || o.getStatus() == 3))
                .map(MallOrder::getPayAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        data.put("todayAmount", todayAmount);
        return data;
    }

    /**
     * 近 7 天订单趋势（应用层聚合）
     */
    public List<Map<String, Object>> trend() {
        LocalDateTime start = LocalDate.now().minusDays(6).atStartOfDay();
        List<MallOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<MallOrder>()
                .ge(MallOrder::getCreateTime, start));

        Map<String, long[]> dayStat = new LinkedHashMap<>();
        Map<String, BigDecimal> dayAmount = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            String key = LocalDate.now().minusDays(i).format(DAY_FORMATTER);
            dayStat.put(key, new long[]{0L, 0L});
            dayAmount.put(key, BigDecimal.ZERO);
        }
        for (MallOrder order : orders) {
            if (order.getCreateTime() == null) {
                continue;
            }
            String key = order.getCreateTime().toLocalDate().format(DAY_FORMATTER);
            long[] stat = dayStat.get(key);
            if (stat == null) {
                continue;
            }
            stat[0]++;
            if (order.getStatus() != null && (order.getStatus() == 1 || order.getStatus() == 3)) {
                stat[1]++;
                if (order.getPayAmount() != null) {
                    dayAmount.merge(key, order.getPayAmount(), BigDecimal::add);
                }
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        dayStat.forEach((day, stat) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", day);
            item.put("orderCount", stat[0]);
            item.put("paidCount", stat[1]);
            item.put("amount", dayAmount.get(day));
            result.add(item);
        });
        return result;
    }

    /**
     * 订单状态分布
     */
    public List<Map<String, Object>> statusDistribution() {
        List<Map<String, Object>> rows = orderMapper.countGroupByStatus();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new HashMap<>(2);
            Object status = row.getOrDefault("status", row.get("STATUS"));
            Object cnt = row.getOrDefault("cnt", row.get("CNT"));
            item.put("status", status);
            item.put("count", cnt);
            result.add(item);
        }
        result.sort(Comparator.comparingInt(m -> Integer.parseInt(String.valueOf(m.get("status")))));
        return result;
    }

    /**
     * 热销商品 TOP5
     */
    public List<Map<String, Object>> topProducts() {
        List<MallOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<MallOrder>()
                .in(MallOrder::getStatus, 1, 3));
        Map<String, long[]> stat = new HashMap<>();
        for (MallOrder order : orders) {
            String name = order.getProductName() == null ? "未知商品" : order.getProductName();
            long qty = order.getQuantity() == null ? 1 : order.getQuantity();
            long amount = order.getPayAmount() == null ? 0 : order.getPayAmount().longValue();
            long[] values = stat.computeIfAbsent(name, k -> new long[2]);
            values[0] += qty;
            values[1] += amount;
        }
        List<Map<String, Object>> result = new ArrayList<>();
        stat.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue()[0], a.getValue()[0]))
                .limit(5)
                .forEach(entry -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("productName", entry.getKey());
                    item.put("quantity", entry.getValue()[0]);
                    item.put("amount", entry.getValue()[1]);
                    result.add(item);
                });
        return result;
    }
}
