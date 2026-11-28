package com.youguocang.service;

import com.youguocang.entity.Product;
import com.youguocang.entity.Review;
import com.youguocang.entity.User;
import com.youguocang.mapper.ProductMapper;
import com.youguocang.mapper.UserMapper;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 评价展示字段填充。
 *
 * <p>{@code t_review} 只存 userId / productId，前端需要展示用户名与商品名，
 * 这里按页批量查一次用户表和商品表补上，避免 N+1 查询。
 */
@Component
public class ReviewViewEnricher {

    private final UserMapper userMapper;
    private final ProductMapper productMapper;

    public ReviewViewEnricher(UserMapper userMapper, ProductMapper productMapper) {
        this.userMapper = userMapper;
        this.productMapper = productMapper;
    }

    public void enrich(List<Review> reviews) {
        if (reviews == null || reviews.isEmpty()) {
            return;
        }

        List<Long> userIds = reviews.stream().map(Review::getUserId).filter(java.util.Objects::nonNull)
                .distinct().toList();
        List<Long> productIds = reviews.stream().map(Review::getProductId).filter(java.util.Objects::nonNull)
                .distinct().toList();

        Map<Long, User> userById = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        Map<Long, Product> productById = productIds.isEmpty() ? Map.of()
                : productMapper.selectBatchIds(productIds).stream()
                        .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));

        for (Review review : reviews) {
            User user = userById.get(review.getUserId());
            if (user != null) {
                review.setUserName(displayName(user));
            }
            Product product = productById.get(review.getProductId());
            if (product != null) {
                review.setProductName(product.getName());
            }
        }
    }

    private String displayName(User user) {
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        return user.getUsername();
    }
}
