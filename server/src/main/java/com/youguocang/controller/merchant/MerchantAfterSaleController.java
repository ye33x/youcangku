package com.youguocang.controller.merchant;

import com.youguocang.common.ApiResult;
import com.youguocang.security.UserContext;
import com.youguocang.service.AfterSaleService;
import com.youguocang.service.OperationLogService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商家售后处理：列表与同意/拒绝。
 */
@RestController
@RequestMapping("/api/merchant/after-sales")
public class MerchantAfterSaleController {

    private final AfterSaleService afterSaleService;
    private final OperationLogService operationLogService;

    public MerchantAfterSaleController(AfterSaleService afterSaleService,
                                       OperationLogService operationLogService) {
        this.afterSaleService = afterSaleService;
        this.operationLogService = operationLogService;
    }

    public record HandleRequest(boolean approve, String remark) {
    }

    @GetMapping
    public ApiResult<List<Map<String, Object>>> list() {
        return ApiResult.ok(afterSaleService.listForMerchant(UserContext.requireUserId()));
    }

    @PutMapping("/{id}/handle")
    public ApiResult<Void> handle(@PathVariable Long id, @RequestBody HandleRequest request) {
        afterSaleService.handleByMerchant(UserContext.requireUserId(), id, request.approve(), request.remark());
        operationLogService.record("AFTER_SALE_HANDLE", "售后#" + id,
                request.approve() ? "商家同意售后" : "商家拒绝售后：" + request.remark());
        return ApiResult.ok(null);
    }
}
