package com.youguocang.controller.publicapi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.youguocang.common.ApiResult;
import com.youguocang.common.PageResult;
import com.youguocang.entity.Review;
import com.youguocang.mapper.ReviewMapper;
import com.youguocang.service.ReviewViewEnricher;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 免登录的商品评价列表：只返回审核通过（status=1）的评价，供商品详情页展示。
 */
@RestController
@RequestMapping("/api/public/reviews")
public class PublicReviewController {

    private final ReviewMapper reviewMapper;
    private final ReviewViewEnricher reviewViewEnricher;

    public PublicReviewController(ReviewMapper reviewMapper, ReviewViewEnricher reviewViewEnricher) {
        this.reviewMapper = reviewMapper;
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
        return ApiResult.ok(PageResult.of(result.getRecords(), result.getTotal(), page, size));
    }
}
