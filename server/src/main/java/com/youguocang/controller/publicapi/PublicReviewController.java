package com.youguocang.controller.publicapi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.youguocang.common.ApiResult;
import com.youguocang.common.PageResult;
import com.youguocang.entity.Review;
import com.youguocang.entity.ReviewReply;
import com.youguocang.mapper.ReviewMapper;
import com.youguocang.mapper.ReviewReplyMapper;
import com.youguocang.service.ReviewViewEnricher;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 免登录的商品评价列表：只返回审核通过（status=1）的评价，供商品详情页展示。
 * 商家回复也只有审核通过（status=1）的才会带出来。
 */
@RestController
@RequestMapping("/api/public/reviews")
public class PublicReviewController {

    private final ReviewMapper reviewMapper;
    private final ReviewReplyMapper reviewReplyMapper;
    private final ReviewViewEnricher reviewViewEnricher;

    public PublicReviewController(ReviewMapper reviewMapper, ReviewReplyMapper reviewReplyMapper,
                                  ReviewViewEnricher reviewViewEnricher) {
        this.reviewMapper = reviewMapper;
        this.reviewReplyMapper = reviewReplyMapper;
        this.reviewViewEnricher = reviewViewEnricher;
    }

    @GetMapping
    public ApiResult<PageResult<Review>> list(@RequestParam Long productId,
                                              @RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size) {
        LambdaQueryWrapper<Review> wrapper = new LambdaQueryWrapper<Review>()
                .eq(Review::getProductId, productId)
                .eq(Review::getStatus, Review.STATUS_APPROVED)
                .orderByDesc(Review::getCreatedAt);
        Page<Review> result = reviewMapper.selectPage(new Page<>(page, size), wrapper);
        reviewViewEnricher.enrich(result.getRecords());
        attachReplies(result.getRecords());
        return ApiResult.ok(PageResult.of(result.getRecords(), result.getTotal(), page, size));
    }

    /** 把「审核通过」的商家回复挂到对应评价上 */
    private void attachReplies(List<Review> reviews) {
        if (reviews == null || reviews.isEmpty()) {
            return;
        }
        List<Long> ids = reviews.stream().map(Review::getId).toList();
        Map<Long, String> replyByReview = reviewReplyMapper.selectList(new LambdaQueryWrapper<ReviewReply>()
                        .in(ReviewReply::getReviewId, ids)
                        .eq(ReviewReply::getStatus, ReviewReply.STATUS_APPROVED))
                .stream()
                .collect(Collectors.toMap(ReviewReply::getReviewId, ReviewReply::getContent, (a, b) -> a));
        reviews.forEach(r -> r.setReplyContent(replyByReview.get(r.getId())));
    }
}
