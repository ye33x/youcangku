package com.youguocang.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.PageResult;
import com.youguocang.entity.Merchant;
import com.youguocang.entity.Order;
import com.youguocang.entity.OrderItem;
import com.youguocang.entity.Shop;
import com.youguocang.entity.User;
import com.youguocang.mapper.MerchantMapper;
import com.youguocang.mapper.OrderItemMapper;
import com.youguocang.mapper.OrderMapper;
import com.youguocang.mapper.ShopMapper;
import com.youguocang.mapper.UserMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台订单查询（管理端，只读）。
 *
 * <p>支持按状态筛选、按订单号/收货人搜索，并回填买家昵称与店铺名。
 */
@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final UserMapper userMapper;
    private final MerchantMapper merchantMapper;
    private final ShopMapper shopMapper;

    public AdminOrderController(OrderMapper orderMapper, OrderItemMapper orderItemMapper,
                                UserMapper userMapper, MerchantMapper merchantMapper, ShopMapper shopMapper) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.userMapper = userMapper;
        this.merchantMapper = merchantMapper;
        this.shopMapper = shopMapper;
    }

    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> list(@RequestParam(required = false) Integer status,
                                                           @RequestParam(required = false) String keyword,
                                                           @RequestParam(defaultValue = "1") long page,
                                                           @RequestParam(defaultValue = "10") long size) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(status != null, Order::getStatus, status)
                .orderByDesc(Order::getCreatedAt);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(Order::getOrderNo, kw).or().like(Order::getReceiver, kw));
        }

        List<Order> all = orderMapper.selectList(wrapper);
        long total = all.size();
        int from = (int) Math.min(Math.max((page - 1) * size, 0), total);
        int to = (int) Math.min(from + size, total);
        List<Order> pageOrders = new ArrayList<>(all.subList(from, to));

        Map<Long, String> buyerById = new LinkedHashMap<>();
        Map<Long, String> shopByMerchant = new LinkedHashMap<>();
        Map<Long, List<OrderItem>> itemsByOrder = new LinkedHashMap<>();

        if (!pageOrders.isEmpty()) {
            List<Long> userIds = pageOrders.stream().map(Order::getUserId).distinct().toList();
            if (!userIds.isEmpty()) {
                for (User u : userMapper.selectBatchIds(userIds)) {
                    buyerById.put(u.getId(),
                            u.getNickname() != null && !u.getNickname().isBlank() ? u.getNickname() : u.getUsername());
                }
            }
            List<Long> merchantIds = pageOrders.stream().map(Order::getMerchantId).distinct().toList();
            if (!merchantIds.isEmpty()) {
                for (Shop s : shopMapper.selectList(new LambdaQueryWrapper<Shop>()
                        .in(Shop::getMerchantId, merchantIds))) {
                    shopByMerchant.put(s.getMerchantId(), s.getShopName());
                }
                for (Merchant m : merchantMapper.selectBatchIds(merchantIds)) {
                    shopByMerchant.putIfAbsent(m.getId(), m.getUsername());
                }
            }
            List<Long> orderIds = pageOrders.stream().map(Order::getId).toList();
            itemsByOrder.putAll(orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                            .in(OrderItem::getOrderId, orderIds))
                    .stream().collect(Collectors.groupingBy(OrderItem::getOrderId)));
        }

        List<Map<String, Object>> rows = pageOrders.stream().map(o -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", o.getId());
            row.put("orderNo", o.getOrderNo());
            row.put("status", o.getStatus());
            row.put("payAmount", o.getPayAmount());
            row.put("receiver", o.getReceiver());
            row.put("receiverPhone", o.getReceiverPhone());
            row.put("createdAt", o.getCreatedAt());
            row.put("buyerName", buyerById.getOrDefault(o.getUserId(), "用户 " + o.getUserId()));
            row.put("shopName", shopByMerchant.getOrDefault(o.getMerchantId(), "商家 " + o.getMerchantId()));
            row.put("items", itemsByOrder.getOrDefault(o.getId(), List.of()));
            return row;
        }).collect(Collectors.toList());

        return ApiResult.ok(PageResult.of(rows, total, page, size));
    }
}
