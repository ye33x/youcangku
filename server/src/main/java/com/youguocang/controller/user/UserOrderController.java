package com.youguocang.controller.user;

import com.youguocang.common.ApiResult;
import com.youguocang.common.PageResult;
import com.youguocang.entity.Order;
import com.youguocang.security.UserContext;
import com.youguocang.service.OperationLogService;
import com.youguocang.service.OrderService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端订单：下单、列表、支付、取消、确认收货。
 */
@RestController
@RequestMapping("/api/user/orders")
public class UserOrderController {

    private final OrderService orderService;
    private final OperationLogService operationLogService;

    public UserOrderController(OrderService orderService, OperationLogService operationLogService) {
        this.orderService = orderService;
        this.operationLogService = operationLogService;
    }

    /** 下单：fromCart=true 取购物车勾选项，否则按 lines 直接下单 */
    @PostMapping
    public ApiResult<List<Order>> create(@RequestBody OrderService.CreateRequest request) {
        List<Order> orders = orderService.create(UserContext.requireUserId(), request);
        operationLogService.record("ORDER_CREATE", "订单 " + orders.get(0).getOrderNo(), "创建订单");
        return ApiResult.ok(orders);
    }

    @GetMapping
    public ApiResult<PageResult<Order>> list(@RequestParam(required = false) Integer status) {
        List<Order> orders = orderService.listForUser(UserContext.requireUserId(), status);
        return ApiResult.ok(PageResult.of(orders, orders.size(), 1, orders.size()));
    }

    @PutMapping("/{id}/pay")
    public ApiResult<Order> pay(@PathVariable Long id) {
        Order order = orderService.pay(UserContext.requireUserId(), id);
        operationLogService.record("ORDER_PAY", "订单 " + order.getOrderNo(), "买家支付");
        return ApiResult.ok(order);
    }

    @PutMapping("/{id}/cancel")
    public ApiResult<Order> cancel(@PathVariable Long id, @RequestBody(required = false) CancelRequest request) {
        Order order = orderService.cancel(UserContext.requireUserId(), id,
                request == null ? null : request.reason());
        operationLogService.record("ORDER_CANCEL", "订单 " + order.getOrderNo(), "买家取消");
        return ApiResult.ok(order);
    }

    @PutMapping("/{id}/confirm")
    public ApiResult<Order> confirm(@PathVariable Long id) {
        Order order = orderService.confirm(UserContext.requireUserId(), id);
        operationLogService.record("ORDER_CONFIRM", "订单 " + order.getOrderNo(), "买家确认收货");
        return ApiResult.ok(order);
    }

    public record CancelRequest(String reason) {
    }
}
