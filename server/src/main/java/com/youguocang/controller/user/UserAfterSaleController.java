package com.youguocang.controller.user;

import com.youguocang.common.ApiResult;
import com.youguocang.security.UserContext;
import com.youguocang.service.AfterSaleService;
import com.youguocang.service.OperationLogService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 买家售后：申请、撤销、申诉平台介入、查看列表。
 */
@RestController
@RequestMapping("/api/user/after-sales")
public class UserAfterSaleController {

    private final AfterSaleService afterSaleService;
    private final OperationLogService operationLogService;

    public UserAfterSaleController(AfterSaleService afterSaleService,
                                   OperationLogService operationLogService) {
        this.afterSaleService = afterSaleService;
        this.operationLogService = operationLogService;
    }

    public record ApplyRequest(Long orderId, Long orderItemId, Integer type, String reason) {
    }

    public record ReasonRequest(String reason) {
    }

    @PostMapping
    public ApiResult<Object> apply(@RequestBody ApplyRequest request) {
        Object result = afterSaleService.apply(UserContext.requireUserId(), request.orderId(),
                request.orderItemId(), request.type(), request.reason());
        operationLogService.record("AFTER_SALE_APPLY", "订单#" + request.orderId(), "买家申请售后：" + request.reason());
        return ApiResult.ok(result);
    }

    @GetMapping
    public ApiResult<List<Map<String, Object>>> list() {
        return ApiResult.ok(afterSaleService.listForUser(UserContext.requireUserId()));
    }

    @PutMapping("/{id}/cancel")
    public ApiResult<Void> cancel(@PathVariable Long id) {
        afterSaleService.cancelByUser(UserContext.requireUserId(), id);
        operationLogService.record("AFTER_SALE_CANCEL", "售后#" + id, "买家撤销售后");
        return ApiResult.ok(null);
    }

    @PutMapping("/{id}/escalate")
    public ApiResult<Void> escalate(@PathVariable Long id, @RequestBody(required = false) ReasonRequest request) {
        afterSaleService.escalate(UserContext.requireUserId(), id, request == null ? null : request.reason());
        operationLogService.record("AFTER_SALE_ESCALATE", "售后#" + id, "买家申请平台介入");
        return ApiResult.ok(null);
    }
}
