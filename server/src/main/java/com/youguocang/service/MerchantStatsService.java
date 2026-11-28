package com.youguocang.service;

import com.youguocang.mapper.MerchantStatsMapper;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * 商家工作台统计：把零散的聚合查询组装成一个响应。
 */
@Service
public class MerchantStatsService {

    private static final int TOP_LIMIT = 5;

    private final MerchantStatsMapper statsMapper;

    public MerchantStatsService(MerchantStatsMapper statsMapper) {
        this.statsMapper = statsMapper;
    }

    public Map<String, Object> stats(Long merchantId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("todayOrders", statsMapper.todayOrderCount(merchantId));
        result.put("todaySales", statsMapper.todaySales(merchantId));
        result.put("totalOrders", statsMapper.totalOrderCount(merchantId));
        result.put("totalSales", statsMapper.totalSales(merchantId));
        result.put("productCount", statsMapper.productCount(merchantId));
        result.put("onSaleCount", statsMapper.onSaleCount(merchantId));
        result.put("lowStockCount", statsMapper.lowStockCount(merchantId));
        result.put("pendingShip", statsMapper.pendingShipCount(merchantId));
        result.put("pendingAfterSale", statsMapper.pendingAfterSaleCount(merchantId));
        result.put("pendingReview", statsMapper.pendingReviewCount(merchantId));
        result.put("monthlySales", monthlySeries(merchantId));
        result.put("topProducts", statsMapper.topProducts(merchantId, TOP_LIMIT));
        return result;
    }

    /** 近 6 个月成交额：查询结果里没有的月份补 0，保证图表不断档。 */
    private List<Map<String, Object>> monthlySeries(Long merchantId) {
        Map<String, BigDecimal> byMonth = new HashMap<>();
        for (Map<String, Object> row : statsMapper.monthlySales(merchantId)) {
            Object ym = row.get("ym");
            Object amount = row.get("amount");
            if (ym != null) {
                byMonth.put(String.valueOf(ym),
                        amount == null ? BigDecimal.ZERO : new BigDecimal(String.valueOf(amount)));
            }
        }

        List<Map<String, Object>> series = new ArrayList<>();
        YearMonth current = YearMonth.now();
        for (int i = 5; i >= 0; i--) {
            String label = current.minusMonths(i).toString();
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("month", label);
            point.put("amount", byMonth.getOrDefault(label, BigDecimal.ZERO));
            series.add(point);
        }
        return series;
    }
}
