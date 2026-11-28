package com.youguocang.controller.merchant;

import com.youguocang.common.ApiResult;
import com.youguocang.common.PageResult;
import com.youguocang.entity.Notification;
import com.youguocang.entity.Order;
import com.youguocang.security.UserContext;
import com.youguocang.service.NotificationService;
import com.youguocang.service.OperationLogService;
import com.youguocang.service.OrderService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商家端订单：列表与发货。
 */
@RestController
@RequestMapping("/api/merchant/orders")
public class MerchantOrderController {

    private final OrderService orderService;
    private final OperationLogService operationLogService;
    private final NotificationService notificationService;

    public MerchantOrderController(OrderService orderService, OperationLogService operationLogService,
                                   NotificationService notificationService) {
        this.orderService = orderService;
        this.operationLogService = operationLogService;
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResult<PageResult<Order>> list(@RequestParam(required = false) Integer status) {
        List<Order> orders = orderService.listForMerchant(UserContext.requireUserId(), status);
        return ApiResult.ok(PageResult.of(orders, orders.size(), 1, orders.size()));
    }

    @PutMapping("/{id}/ship")
    public ApiResult<Order> ship(@PathVariable Long id) {
        Order order = orderService.ship(UserContext.requireUserId(), id);
        operationLogService.record("ORDER_SHIP", "订单 " + order.getOrderNo(), "商家发货");
        notificationService.notify(order.getUserId(), Notification.TYPE_ORDER,
                "订单已发货", "你的订单 " + order.getOrderNo() + " 已由商家发货，请注意查收。", order.getId());
        return ApiResult.ok(order);
    }
}
