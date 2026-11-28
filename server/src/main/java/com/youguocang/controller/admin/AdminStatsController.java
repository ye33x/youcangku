package com.youguocang.controller.admin;

import com.youguocang.common.ApiResult;
import com.youguocang.mapper.AdminStatsMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台总览统计（管理端）。
 */
@RestController
@RequestMapping("/api/admin/stats")
public class AdminStatsController {

    private final AdminStatsMapper statsMapper;

    public AdminStatsController(AdminStatsMapper statsMapper) {
        this.statsMapper = statsMapper;
    }

    @GetMapping
    public ApiResult<Map<String, Object>> stats() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("merchantCount", statsMapper.merchantCount());
        result.put("userCount", statsMapper.userCount());
        result.put("productCount", statsMapper.productCount());
        result.put("onSaleCount", statsMapper.onSaleCount());
        result.put("pendingReview", statsMapper.pendingReviewCount());
        result.put("pendingReply", statsMapper.pendingReplyCount());
        result.put("pendingAfterSale", statsMapper.pendingAfterSaleCount());
        result.put("todayOrders", statsMapper.todayOrderCount());
        result.put("todaySales", statsMapper.todaySales());
        result.put("totalSales", statsMapper.totalSales());

        List<Map<String, Object>> categoryStats = new ArrayList<>();
        for (Map<String, Object> row : statsMapper.categorySales()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", row.get("name"));
            item.put("value", row.get("sales"));
            categoryStats.add(item);
        }
        result.put("categoryStats", categoryStats);
        return ApiResult.ok(result);
    }
}
