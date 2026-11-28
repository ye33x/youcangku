package com.youguocang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.AfterSale;
import com.youguocang.entity.Notification;
import com.youguocang.entity.Order;
import com.youguocang.entity.OrderItem;
import com.youguocang.entity.Product;
import com.youguocang.entity.Shop;
import com.youguocang.entity.User;
import com.youguocang.mapper.AfterSaleMapper;
import com.youguocang.mapper.OrderItemMapper;
import com.youguocang.mapper.OrderMapper;
import com.youguocang.mapper.ProductMapper;
import com.youguocang.mapper.ShopMapper;
import com.youguocang.mapper.UserMapper;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 售后主流程：申请 → 商家处理 →（可选）平台介入 → 完成/拒绝。
 */
@Service
public class AfterSaleService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final AfterSaleMapper afterSaleMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ProductMapper productMapper;
    private final UserMapper userMapper;
    private final ShopMapper shopMapper;
    private final NotificationService notificationService;

    public AfterSaleService(AfterSaleMapper afterSaleMapper, OrderMapper orderMapper,
                            OrderItemMapper orderItemMapper, ProductMapper productMapper,
                            UserMapper userMapper, ShopMapper shopMapper,
                            NotificationService notificationService) {
        this.afterSaleMapper = afterSaleMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.productMapper = productMapper;
        this.userMapper = userMapper;
        this.shopMapper = shopMapper;
        this.notificationService = notificationService;
    }

    /** 买家申请售后 */
    @Transactional
    public AfterSale apply(Long userId, Long orderId, Long orderItemId, Integer type, String reason) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !userId.equals(order.getUserId())) {
            throw new BizException(BizCode.NOT_FOUND, "订单不存在");
        }
        if (order.getStatus() == null || order.getStatus() == Order.STATUS_UNPAID
                || order.getStatus() == Order.STATUS_CANCELLED) {
            throw new BizException(BizCode.CONFLICT, "当前订单状态不支持申请售后");
        }
        Long active = afterSaleMapper.selectCount(new LambdaQueryWrapper<AfterSale>()
                .eq(AfterSale::getOrderId, orderId)
                .in(AfterSale::getStatus, AfterSale.STATUS_PENDING, AfterSale.STATUS_AGREED,
                        AfterSale.STATUS_ARBITRATING));
        if (active != null && active > 0) {
            throw new BizException(BizCode.CONFLICT, "该订单已有处理中的售后申请");
        }
        if (reason == null || reason.isBlank()) {
            throw new BizException(BizCode.BAD_REQUEST, "请填写申请原因");
        }
        if (reason.trim().length() > 255) {
            throw new BizException(BizCode.BAD_REQUEST, "申请原因不能超过 255 字");
        }

        AfterSale afterSale = new AfterSale();
        afterSale.setAfterSaleNo(genNo());
        afterSale.setOrderId(orderId);
        afterSale.setOrderItemId(orderItemId);
        afterSale.setUserId(userId);
        afterSale.setMerchantId(order.getMerchantId());
        afterSale.setType(type == null ? AfterSale.TYPE_REFUND : type);
        afterSale.setReason(reason.trim());
        afterSale.setStatus(AfterSale.STATUS_PENDING);
        afterSaleMapper.insert(afterSale);

        order.setStatus(Order.STATUS_AFTER_SALE);
        orderMapper.updateById(order);
        return afterSale;
    }

    /** 买家撤销（仅待商家处理时） */
    @Transactional
    public AfterSale cancelByUser(Long userId, Long id) {
        AfterSale afterSale = requireOwnedByUser(userId, id);
        if (afterSale.getStatus() != AfterSale.STATUS_PENDING) {
            throw new BizException(BizCode.CONFLICT, "商家已受理，无法撤销");
        }
        afterSale.setStatus(AfterSale.STATUS_CANCELLED);
        afterSale.setHandledAt(LocalDateTime.now());
        afterSaleMapper.updateById(afterSale);
        restoreOrderStatus(afterSale.getOrderId());
        return afterSale;
    }

    /** 商家处理：同意则直接完成退款；拒绝则退回买家 */
    @Transactional
    public AfterSale handleByMerchant(Long merchantId, Long id, boolean approve, String remark) {
        AfterSale afterSale = requireExists(id);
        if (!merchantId.equals(afterSale.getMerchantId())) {
            throw new BizException(BizCode.FORBIDDEN, "无权处理该售后单");
        }
        if (afterSale.getStatus() != AfterSale.STATUS_PENDING) {
            throw new BizException(BizCode.CONFLICT, "该售后单已被处理");
        }

        afterSale.setMerchantRemark(remark);
        afterSale.setHandledAt(LocalDateTime.now());
        if (approve) {
            afterSale.setStatus(AfterSale.STATUS_AGREED);
            afterSaleMapper.updateById(afterSale);
            completeRefund(afterSale);
            notificationService.notify(afterSale.getUserId(), Notification.TYPE_AFTER_SALE,
                    "售后已处理：商家同意退款",
                    "售后单 " + afterSale.getAfterSaleNo() + " 商家已同意，退款将原路退回。"
                            + (remark == null || remark.isBlank() ? "" : "商家说明：" + remark),
                    afterSale.getId());
        } else {
            afterSale.setStatus(AfterSale.STATUS_REJECTED);
            afterSaleMapper.updateById(afterSale);
            restoreOrderStatus(afterSale.getOrderId());
            notificationService.notify(afterSale.getUserId(), Notification.TYPE_AFTER_SALE,
                    "售后已处理：商家拒绝",
                    "售后单 " + afterSale.getAfterSaleNo() + " 商家已拒绝。"
                            + (remark == null || remark.isBlank() ? "" : "商家说明：" + remark)
                            + " 如不认可，可申请平台介入。",
                    afterSale.getId());
        }
        return afterSale;
    }

    /** 买家申诉到平台 */
    @Transactional
    public AfterSale escalate(Long userId, Long id, String reason) {
        AfterSale afterSale = requireOwnedByUser(userId, id);
        if (afterSale.getStatus() != AfterSale.STATUS_REJECTED) {
            throw new BizException(BizCode.CONFLICT, "只有商家拒绝后才能申请平台介入");
        }
        afterSale.setStatus(AfterSale.STATUS_ARBITRATING);
        afterSale.setReason(afterSale.getReason() + " | 申诉：" + (reason == null ? "" : reason));
        afterSaleMapper.updateById(afterSale);
        return afterSale;
    }

    /** 平台裁定 */
    @Transactional
    public AfterSale arbitrate(Long adminId, Long id, boolean supportBuyer, String remark) {
        AfterSale afterSale = requireExists(id);
        if (afterSale.getStatus() != AfterSale.STATUS_ARBITRATING) {
            throw new BizException(BizCode.CONFLICT, "该售后单不在平台介入中");
        }
        afterSale.setAdminId(adminId);
        afterSale.setAdminRemark(remark);
        afterSale.setHandledAt(LocalDateTime.now());
        if (supportBuyer) {
            afterSaleMapper.updateById(afterSale);
            completeRefund(afterSale);
            notificationService.notify(afterSale.getUserId(), Notification.TYPE_AFTER_SALE,
                    "平台裁定：支持买家",
                    "售后单 " + afterSale.getAfterSaleNo() + " 平台已裁定支持买家，退款将原路退回。"
                            + (remark == null || remark.isBlank() ? "" : "裁定说明：" + remark),
                    afterSale.getId());
        } else {
            afterSale.setStatus(AfterSale.STATUS_REJECTED);
            afterSaleMapper.updateById(afterSale);
            restoreOrderStatus(afterSale.getOrderId());
            notificationService.notify(afterSale.getUserId(), Notification.TYPE_AFTER_SALE,
                    "平台裁定：支持商家",
                    "售后单 " + afterSale.getAfterSaleNo() + " 平台已裁定支持商家，申请被驳回。"
                            + (remark == null || remark.isBlank() ? "" : "裁定说明：" + remark),
                    afterSale.getId());
        }
        return afterSale;
    }

    /** 退款完成：回滚库存 + 订单置为已取消 */
    private void completeRefund(AfterSale afterSale) {
        afterSale.setStatus(AfterSale.STATUS_DONE);
        afterSaleMapper.updateById(afterSale);

        List<OrderItem> items = afterSale.getOrderItemId() != null
                ? List.of(orderItemMapper.selectById(afterSale.getOrderItemId()))
                : orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, afterSale.getOrderId()));
        for (OrderItem item : items) {
            if (item == null) {
                continue;
            }
            Product product = productMapper.selectById(item.getProductId());
            if (product != null) {
                product.setStock((product.getStock() == null ? 0 : product.getStock()) + item.getQuantity());
                productMapper.updateById(product);
            }
        }

        Order order = orderMapper.selectById(afterSale.getOrderId());
        if (order != null) {
            order.setStatus(Order.STATUS_CANCELLED);
            orderMapper.updateById(order);
        }
    }

    /** 售后结束但未退款：把订单状态还原到申请前 */
    private void restoreOrderStatus(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            return;
        }
        int restored;
        if (order.getFinishedAt() != null) {
            restored = Order.STATUS_FINISHED;
        } else if (order.getShippedAt() != null) {
            restored = Order.STATUS_SHIPPED;
        } else if (order.getPaidAt() != null) {
            restored = Order.STATUS_UNSHIPPED;
        } else {
            restored = Order.STATUS_UNPAID;
        }
        order.setStatus(restored);
        orderMapper.updateById(order);
    }

    /* ---------------- 查询 ---------------- */

    public List<Map<String, Object>> listForUser(Long userId) {
        return enrich(afterSaleMapper.selectList(new LambdaQueryWrapper<AfterSale>()
                .eq(AfterSale::getUserId, userId)
                .orderByDesc(AfterSale::getCreatedAt)));
    }

    public List<Map<String, Object>> listForMerchant(Long merchantId) {
        return enrich(afterSaleMapper.selectList(new LambdaQueryWrapper<AfterSale>()
                .eq(AfterSale::getMerchantId, merchantId)
                .orderByAsc(AfterSale::getStatus)
                .orderByDesc(AfterSale::getCreatedAt)));
    }

    public List<Map<String, Object>> listAll(Integer status) {
        return enrich(afterSaleMapper.selectList(new LambdaQueryWrapper<AfterSale>()
                .eq(status != null, AfterSale::getStatus, status)
                .orderByAsc(AfterSale::getStatus)
                .orderByDesc(AfterSale::getCreatedAt)));
    }

    private List<Map<String, Object>> enrich(List<AfterSale> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = list.stream().map(AfterSale::getOrderId).distinct().toList();
        Map<Long, Order> orderById = orderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(Order::getId, o -> o, (a, b) -> a));

        List<Long> userIds = list.stream().map(AfterSale::getUserId).distinct().toList();
        Map<Long, String> buyerById = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(
                        User::getId,
                        u -> u.getNickname() != null && !u.getNickname().isBlank() ? u.getNickname() : u.getUsername(),
                        (a, b) -> a));

        List<Long> merchantIds = list.stream().map(AfterSale::getMerchantId).distinct().toList();
        Map<Long, String> shopByMerchant = merchantIds.isEmpty() ? Map.of()
                : shopMapper.selectList(new LambdaQueryWrapper<Shop>().in(Shop::getMerchantId, merchantIds))
                        .stream().collect(Collectors.toMap(Shop::getMerchantId, Shop::getShopName, (a, b) -> a));

        Map<Long, OrderItem> itemById = list.stream().map(AfterSale::getOrderItemId)
                .filter(java.util.Objects::nonNull).distinct().toList().isEmpty() ? Map.of()
                : orderItemMapper.selectBatchIds(list.stream().map(AfterSale::getOrderItemId)
                        .filter(java.util.Objects::nonNull).distinct().toList())
                        .stream().collect(Collectors.toMap(OrderItem::getId, i -> i, (a, b) -> a));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (AfterSale a : list) {
            Order order = orderById.get(a.getOrderId());
            OrderItem item = a.getOrderItemId() == null ? null : itemById.get(a.getOrderItemId());
            String productName;
            if (item != null) {
                productName = item.getProductName();
            } else if (order != null) {
                List<OrderItem> orderItems = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, order.getId()));
                productName = orderItems.isEmpty() ? "订单 " + order.getOrderNo()
                        : orderItems.get(0).getProductName() + (orderItems.size() > 1 ? " 等 " + orderItems.size() + " 件" : "");
            } else {
                productName = "—";
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", a.getId());
            row.put("afterSaleNo", a.getAfterSaleNo());
            row.put("orderId", a.getOrderId());
            row.put("orderNo", order == null ? "—" : order.getOrderNo());
            row.put("orderAmount", order == null ? null : order.getPayAmount());
            row.put("type", a.getType());
            row.put("reason", a.getReason());
            row.put("status", a.getStatus());
            row.put("merchantRemark", a.getMerchantRemark());
            row.put("adminRemark", a.getAdminRemark());
            row.put("createdAt", a.getCreatedAt());
            row.put("buyerName", buyerById.getOrDefault(a.getUserId(), "用户 " + a.getUserId()));
            row.put("shopName", shopByMerchant.getOrDefault(a.getMerchantId(), "商家 " + a.getMerchantId()));
            row.put("productName", productName);
            rows.add(row);
        }
        return rows;
    }

    private AfterSale requireExists(Long id) {
        AfterSale afterSale = afterSaleMapper.selectById(id);
        if (afterSale == null) {
            throw new BizException(BizCode.NOT_FOUND, "售后单不存在");
        }
        return afterSale;
    }

    private AfterSale requireOwnedByUser(Long userId, Long id) {
        AfterSale afterSale = requireExists(id);
        if (!userId.equals(afterSale.getUserId())) {
            throw new BizException(BizCode.FORBIDDEN, "无权操作该售后单");
        }
        return afterSale;
    }

    private String genNo() {
        return "AS" + LocalDateTime.now().format(NO_FMT)
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
