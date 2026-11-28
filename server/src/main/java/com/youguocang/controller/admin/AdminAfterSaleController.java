package com.youguocang.controller.admin;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台售后：查看全部售后单，并对「平台介入中」的做裁定。
 */
@RestController
@RequestMapping("/api/admin/after-sales")
public class AdminAfterSaleController {

    private final AfterSaleService afterSaleService;
    private final OperationLogService operationLogService;

    public AdminAfterSaleController(AfterSaleService afterSaleService,
                                    OperationLogService operationLogService) {
        this.afterSaleService = afterSaleService;
        this.operationLogService = operationLogService;
    }

    public record ArbitrateRequest(boolean supportBuyer, String remark) {
    }

    @GetMapping
    public ApiResult<List<Map<String, Object>>> list(@RequestParam(required = false) Integer status) {
        return ApiResult.ok(afterSaleService.listAll(status));
    }

    @PutMapping("/{id}/arbitrate")
    public ApiResult<Void> arbitrate(@PathVariable Long id, @RequestBody ArbitrateRequest request) {
        afterSaleService.arbitrate(UserContext.requireUserId(), id, request.supportBuyer(), request.remark());
        operationLogService.record("AFTER_SALE_ARBITRATE", "售后#" + id,
                request.supportBuyer() ? "裁定支持买家" : "裁定支持商家" + "：" + request.remark());
        return ApiResult.ok(null);
    }
}
