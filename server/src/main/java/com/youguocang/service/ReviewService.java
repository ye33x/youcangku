package com.youguocang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.Order;
import com.youguocang.entity.OrderItem;
import com.youguocang.entity.Review;
import com.youguocang.entity.ReviewKeyword;
import com.youguocang.mapper.OrderItemMapper;
import com.youguocang.mapper.OrderMapper;
import com.youguocang.mapper.ReviewKeywordMapper;
import com.youguocang.mapper.ReviewMapper;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 评价提交。
 *
 * <p>自动审核规则：内容命中关键词库 → 待人工复核（status=0）；
 * 未命中 → 自动通过（status=1），直接对前台可见。
 */
@Service
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final ReviewKeywordMapper reviewKeywordMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;

    public ReviewService(ReviewMapper reviewMapper, ReviewKeywordMapper reviewKeywordMapper,
                         OrderMapper orderMapper, OrderItemMapper orderItemMapper) {
        this.reviewMapper = reviewMapper;
        this.reviewKeywordMapper = reviewKeywordMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
    }

    public record SubmitRequest(Long orderItemId, Integer score, String content, String images) {
    }

    public record SubmitResult(Review review, List<String> hitKeywords) {
    }

    @Transactional
    public SubmitResult submit(Long userId, SubmitRequest request) {
        if (request.orderItemId() == null) {
            throw new BizException(BizCode.BAD_REQUEST, "缺少订单明细");
        }
        if (request.content() == null || request.content().trim().isEmpty()) {
            throw new BizException(BizCode.BAD_REQUEST, "请填写评价内容");
        }
        String content = request.content().trim();
        if (content.length() > 1000) {
            throw new BizException(BizCode.BAD_REQUEST, "评价内容不能超过 1000 字");
        }
        int score = request.score() == null ? 5 : request.score();
        if (score < 1 || score > 5) {
            throw new BizException(BizCode.BAD_REQUEST, "评分必须在 1-5 之间");
        }

        OrderItem item = orderItemMapper.selectById(request.orderItemId());
        if (item == null) {
            throw new BizException(BizCode.NOT_FOUND, "订单明细不存在");
        }
        Order order = orderMapper.selectById(item.getOrderId());
        if (order == null || !userId.equals(order.getUserId())) {
            throw new BizException(BizCode.FORBIDDEN, "无权评价该订单");
        }
        if (order.getStatus() == null || order.getStatus() != Order.STATUS_FINISHED) {
            throw new BizException(BizCode.CONFLICT, "订单完成后才能评价");
        }
        if (item.getReviewed() != null && item.getReviewed() == 1) {
            throw new BizException(BizCode.CONFLICT, "该商品已评价过了");
        }
        Long exists = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderItemId, item.getId()));
        if (exists != null && exists > 0) {
            throw new BizException(BizCode.CONFLICT, "该商品已评价过了");
        }

        List<ReviewKeyword> hits = scanKeywords(content);
        Review review = new Review();
        review.setOrderItemId(item.getId());
        review.setOrderId(order.getId());
        review.setUserId(userId);
        review.setProductId(item.getProductId());
        review.setMerchantId(order.getMerchantId());
        review.setScore(score);
        review.setContent(content);
        review.setImages(request.images());
        review.setStatus(hits.isEmpty() ? Review.STATUS_APPROVED : Review.STATUS_PENDING);
        reviewMapper.insert(review);

        item.setReviewed(1);
        orderItemMapper.updateById(item);

        // 命中计数累加，供管理端「关键词库」展示
        for (ReviewKeyword hit : hits) {
            reviewKeywordMapper.update(null, new LambdaUpdateWrapper<ReviewKeyword>()
                    .eq(ReviewKeyword::getId, hit.getId())
                    .setSql("hit_count = hit_count + 1"));
        }

        return new SubmitResult(review, hits.stream().map(ReviewKeyword::getWord).toList());
    }

    /** 命中检测：不区分大小写，返回命中的关键词实体。 */
    private List<ReviewKeyword> scanKeywords(String content) {
        List<ReviewKeyword> keywords = reviewKeywordMapper.selectList(
                new LambdaQueryWrapper<ReviewKeyword>().eq(ReviewKeyword::getEnabled, 1));
        List<ReviewKeyword> hits = new ArrayList<>();
        String lower = content.toLowerCase();
        for (ReviewKeyword keyword : keywords) {
            String word = keyword.getWord();
            if (word != null && !word.isBlank() && lower.contains(word.toLowerCase())) {
                hits.add(keyword);
            }
        }
        return hits;
    }
}
