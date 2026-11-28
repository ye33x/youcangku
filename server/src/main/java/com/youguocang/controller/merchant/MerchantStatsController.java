package com.youguocang.controller.merchant;

import com.youguocang.common.ApiResult;
import com.youguocang.security.UserContext;
import com.youguocang.service.MerchantStatsService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商家工作台统计。
 */
@RestController
@RequestMapping("/api/merchant/stats")
public class MerchantStatsController {

    private final MerchantStatsService statsService;

    public MerchantStatsController(MerchantStatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping
    public ApiResult<Map<String, Object>> stats() {
        return ApiResult.ok(statsService.stats(UserContext.requireUserId()));
    }
}
