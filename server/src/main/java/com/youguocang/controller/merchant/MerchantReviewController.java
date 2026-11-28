package com.youguocang.controller.merchant;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.common.PageResult;
import com.youguocang.entity.Review;
import com.youguocang.entity.ReviewReply;
import com.youguocang.mapper.ReviewMapper;
import com.youguocang.mapper.ReviewReplyMapper;
import com.youguocang.security.UserContext;
import com.youguocang.service.OperationLogService;
import com.youguocang.service.ReviewViewEnricher;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商家评价管理：查看自己商品的评价，并回复（回复同样需平台审核）。
 */
@RestController
@RequestMapping("/api/merchant/reviews")
public class MerchantReviewController {

    private final ReviewMapper reviewMapper;
    private final ReviewReplyMapper reviewReplyMapper;
    private final ReviewViewEnricher reviewViewEnricher;
    private final OperationLogService operationLogService;

    public MerchantReviewController(ReviewMapper reviewMapper, ReviewReplyMapper reviewReplyMapper,
                                    ReviewViewEnricher reviewViewEnricher,
                                    OperationLogService operationLogService) {
        this.reviewMapper = reviewMapper;
        this.reviewReplyMapper = reviewReplyMapper;
        this.reviewViewEnricher = reviewViewEnricher;
        this.operationLogService = operationLogService;
    }

    public record ReplyRequest(String content) {
    }

    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> list(@RequestParam(required = false) Integer status,
                                                           @RequestParam(defaultValue = "1") long page,
                                                           @RequestParam(defaultValue = "10") long size) {
        Long merchantId = UserContext.requireUserId();
        List<Review> all = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getMerchantId, merchantId)
                .eq(status != null, Review::getStatus, status)
                .orderByDesc(Review::getCreatedAt));
        reviewViewEnricher.enrich(all);

        long total = all.size();
        int from = (int) Math.min(Math.max((page - 1) * size, 0), total);
        int to = (int) Math.min(from + size, total);
        List<Review> pageReviews = new ArrayList<>(all.subList(from, to));

        Map<Long, ReviewReply> replyByReview = pageReviews.isEmpty() ? Map.of()
                : reviewReplyMapper.selectList(new LambdaQueryWrapper<ReviewReply>()
                                .in(ReviewReply::getReviewId, pageReviews.stream().map(Review::getId).toList()))
                        .stream()
                        .collect(Collectors.toMap(ReviewReply::getReviewId, r -> r, (a, b) -> a));

        List<Map<String, Object>> rows = pageReviews.stream().map(r -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", r.getId());
            row.put("score", r.getScore());
            row.put("content", r.getContent());
            row.put("status", r.getStatus());
            row.put("createdAt", r.getCreatedAt());
            row.put("userName", r.getUserName());
            row.put("productName", r.getProductName());
            ReviewReply reply = replyByReview.get(r.getId());
            row.put("reply", reply == null ? null : reply.getContent());
            row.put("replyStatus", reply == null ? null : reply.getStatus());
            row.put("replyId", reply == null ? null : reply.getId());
            return row;
        }).collect(Collectors.toList());

        return ApiResult.ok(PageResult.of(rows, total, page, size));
    }

    /** 回复评价；已回复过则覆盖内容并重新进入待审核 */
    @PostMapping("/{id}/reply")
    public ApiResult<Map<String, Object>> reply(@PathVariable Long id, @RequestBody ReplyRequest request) {
        Long merchantId = UserContext.requireUserId();
        if (request.content() == null || request.content().isBlank()) {
            throw new BizException(BizCode.BAD_REQUEST, "请填写回复内容");
        }
        String content = request.content().trim();
        if (content.length() > 500) {
            throw new BizException(BizCode.BAD_REQUEST, "回复内容不能超过 500 字");
        }

        Review review = reviewMapper.selectById(id);
        if (review == null || !merchantId.equals(review.getMerchantId())) {
            throw new BizException(BizCode.NOT_FOUND, "评价不存在");
        }

        ReviewReply reply = reviewReplyMapper.selectOne(new LambdaQueryWrapper<ReviewReply>()
                .eq(ReviewReply::getReviewId, id)
                .last("LIMIT 1"));
        if (reply == null) {
            reply = new ReviewReply();
            reply.setReviewId(id);
            reply.setMerchantId(merchantId);
            reply.setContent(content);
            reply.setStatus(ReviewReply.STATUS_PENDING);
            reviewReplyMapper.insert(reply);
        } else {
            reply.setContent(content);
            reply.setStatus(ReviewReply.STATUS_PENDING);
            reply.setAuditedAt(null);
            reviewReplyMapper.updateById(reply);
        }

        operationLogService.record("REVIEW_REPLY", "评价#" + id, "商家回复：" + content);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("replyId", reply.getId());
        res.put("content", reply.getContent());
        res.put("status", reply.getStatus());
        res.put("updatedAt", LocalDateTime.now());
        return ApiResult.ok(res);
    }
}
