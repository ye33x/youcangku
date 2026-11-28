package com.youguocang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.Address;
import com.youguocang.entity.CartItem;
import com.youguocang.entity.Order;
import com.youguocang.entity.OrderItem;
import com.youguocang.entity.Product;
import com.youguocang.mapper.AddressMapper;
import com.youguocang.mapper.CartItemMapper;
import com.youguocang.mapper.OrderItemMapper;
import com.youguocang.mapper.OrderMapper;
import com.youguocang.mapper.ProductMapper;
import java.math.BigDecimal;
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
 * 订单主流程。
 *
 * <p>支持两种下单来源：
 * <ul>
 *   <li>购物车结算：取 t_cart_item 中 checked=1 的行，按商家拆单</li>
 *   <li>立即购买：直接传 productId + quantity</li>
 * </ul>
 *
 * <p>金额以后端商品价格为准，前端传的价格一律不采信（防篡改）。
 */
@Service
public class OrderService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CartItemMapper cartItemMapper;
    private final ProductMapper productMapper;
    private final AddressMapper addressMapper;

    public OrderService(OrderMapper orderMapper, OrderItemMapper orderItemMapper,
                        CartItemMapper cartItemMapper, ProductMapper productMapper,
                        AddressMapper addressMapper) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.cartItemMapper = cartItemMapper;
        this.productMapper = productMapper;
        this.addressMapper = addressMapper;
    }

    /** 下单请求中的一行 */
    public record Line(Long productId, Integer quantity) {
    }

    public record CreateRequest(List<Line> lines, Long addressId,
                                String receiver, String receiverPhone, String receiverAddr,
                                String remark, boolean fromCart) {
    }
    @Transactional
    public List<Order> create(Long userId, CreateRequest request) {
        List<Line> lines = request.lines();

        // 购物车结算：前端不传明细，由后端读取 checked=1 的行
        if (request.fromCart()) {
            List<CartItem> cartItems = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                    .eq(CartItem::getUserId, userId)
                    .eq(CartItem::getChecked, 1));
            if (!cartItems.isEmpty()) {
                lines = cartItems.stream()
                        .map(c -> new Line(c.getProductId(), c.getQuantity()))
                        .toList();
            }
        }

        if (lines == null || lines.isEmpty()) {
            throw new BizException(BizCode.BAD_REQUEST, "没有可下单的商品");
        }

        // 优先使用 addressId（服务端查库，防篡改）；否则用请求里带的收货信息
        String receiver;
        String receiverPhone;
        String receiverAddr;
        if (request.addressId() != null) {
            Address address = addressMapper.selectById(request.addressId());
            if (address == null || !userId.equals(address.getUserId())) {
                throw new BizException(BizCode.NOT_FOUND, "收货地址不存在");
            }
            receiver = address.getReceiver();
            receiverPhone = address.getPhone();
            receiverAddr = address.fullAddress();
        } else {
            if (request.receiver() == null || request.receiverAddr() == null) {
                throw new BizException(BizCode.BAD_REQUEST, "请选择收货地址");
            }
            receiver = request.receiver();
            receiverPhone = request.receiverPhone();
            receiverAddr = request.receiverAddr();
        }

        // 1. 校验商品、按商家分组
        Map<Long, List<Line>> byMerchant = new LinkedHashMap<>();
        Map<Long, Product> productById = new LinkedHashMap<>();
        for (Line line : lines) {
            Product product = productMapper.selectById(line.productId());
            if (product == null || product.getStatus() == null || product.getStatus() != 1) {
                throw new BizException(BizCode.NOT_FOUND, "商品已下架：" + line.productId());
            }
            int qty = line.quantity() == null || line.quantity() <= 0 ? 1 : line.quantity();
            if (product.getStock() != null && product.getStock() < qty) {
                throw new BizException(BizCode.CONFLICT, "库存不足：" + product.getName());
            }
            productById.put(product.getId(), product);
            byMerchant.computeIfAbsent(product.getMerchantId(), k -> new ArrayList<>())
                    .add(new Line(product.getId(), qty));
        }

        // 2. 按商家拆单
        List<Order> created = new ArrayList<>();
        for (Map.Entry<Long, List<Line>> entry : byMerchant.entrySet()) {
            BigDecimal total = BigDecimal.ZERO;
            for (Line line : entry.getValue()) {
                Product p = productById.get(line.productId());
                total = total.add(p.getPrice().multiply(BigDecimal.valueOf(line.quantity())));
            }

            Order order = new Order();
            order.setOrderNo(genOrderNo());
            order.setUserId(userId);
            order.setMerchantId(entry.getKey());
            order.setStatus(Order.STATUS_UNPAID);
            order.setTotalAmount(total);
            order.setPayAmount(total);
            order.setReceiver(receiver);
            order.setReceiverPhone(receiverPhone);
            order.setReceiverAddr(receiverAddr);
            order.setRemark(request.remark());
            orderMapper.insert(order);

            for (Line line : entry.getValue()) {
                Product p = productById.get(line.productId());
                BigDecimal amount = p.getPrice().multiply(BigDecimal.valueOf(line.quantity()));
                OrderItem item = new OrderItem();
                item.setOrderId(order.getId());
                item.setProductId(p.getId());
                item.setProductName(p.getName());
                item.setProductImage(p.getMainImage());
                item.setSpec(p.getSpec());
                item.setPrice(p.getPrice());
                item.setQuantity(line.quantity());
                item.setAmount(amount);
                item.setReviewed(0);
                orderItemMapper.insert(item);

                // 扣库存
                p.setStock(p.getStock() - line.quantity());
                productMapper.updateById(p);
            }
            created.add(order);
        }

        // 3. 购物车结算时清空已勾选行
        if (request.fromCart()) {
            cartItemMapper.delete(new LambdaQueryWrapper<CartItem>()
                    .eq(CartItem::getUserId, userId)
                    .eq(CartItem::getChecked, 1));
        }
        return created;
    }

    public List<Order> listForUser(Long userId, Integer status) {
        List<Order> orders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .eq(status != null, Order::getStatus, status)
                .orderByDesc(Order::getCreatedAt));
        fillItems(orders);
        return orders;
    }

    public List<Order> listForMerchant(Long merchantId, Integer status) {
        List<Order> orders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getMerchantId, merchantId)
                .eq(status != null, Order::getStatus, status)
                .orderByDesc(Order::getCreatedAt));
        fillItems(orders);
        return orders;
    }

    /** 订单明细回填（不落库） */
    private void fillItems(List<Order> orders) {
        if (orders.isEmpty()) {
            return;
        }
        List<Long> ids = orders.stream().map(Order::getId).toList();
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .in(OrderItem::getOrderId, ids));
        Map<Long, List<OrderItem>> byOrder = items.stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId));
        orders.forEach(o -> o.setItems(byOrder.getOrDefault(o.getId(), List.of())));
    }

    @Transactional
    public Order pay(Long userId, Long orderId) {
        Order order = requireOwnedByUser(userId, orderId);
        if (order.getStatus() != Order.STATUS_UNPAID) {
            throw new BizException(BizCode.CONFLICT, "当前状态不可支付");
        }
        order.setStatus(Order.STATUS_UNSHIPPED);
        order.setPaidAt(LocalDateTime.now());
        orderMapper.updateById(order);
        return order;
    }

    @Transactional
    public Order cancel(Long userId, Long orderId, String reason) {
        Order order = requireOwnedByUser(userId, orderId);
        if (order.getStatus() != Order.STATUS_UNPAID && order.getStatus() != Order.STATUS_UNSHIPPED) {
            throw new BizException(BizCode.CONFLICT, "当前状态不可取消");
        }
        order.setStatus(Order.STATUS_CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        if (reason != null && !reason.isBlank()) {
            order.setRemark((order.getRemark() == null ? "" : order.getRemark() + "；") + "取消原因：" + reason);
        }
        orderMapper.updateById(order);
        restoreStock(orderId);
        return order;
    }

    @Transactional
    public Order confirm(Long userId, Long orderId) {
        Order order = requireOwnedByUser(userId, orderId);
        if (order.getStatus() != Order.STATUS_SHIPPED) {
            throw new BizException(BizCode.CONFLICT, "当前状态不可确认收货");
        }
        order.setStatus(Order.STATUS_FINISHED);
        order.setFinishedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        return order;
    }

    @Transactional
    public Order ship(Long merchantId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !merchantId.equals(order.getMerchantId())) {
            throw new BizException(BizCode.FORBIDDEN, "无权操作该订单");
        }
        if (order.getStatus() != Order.STATUS_UNSHIPPED) {
            throw new BizException(BizCode.CONFLICT, "当前状态不可发货");
        }
        order.setStatus(Order.STATUS_SHIPPED);
        order.setShippedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        return order;
    }

    private Order requireOwnedByUser(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !userId.equals(order.getUserId())) {
            throw new BizException(BizCode.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    /** 取消订单后回滚库存 */
    private void restoreStock(Long orderId) {
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId));
        for (OrderItem item : items) {
            Product product = productMapper.selectById(item.getProductId());
            if (product != null) {
                product.setStock((product.getStock() == null ? 0 : product.getStock()) + item.getQuantity());
                productMapper.updateById(product);
            }
        }
    }

    private String genOrderNo() {
        return "YG" + LocalDateTime.now().format(NO_FMT)
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }
}
