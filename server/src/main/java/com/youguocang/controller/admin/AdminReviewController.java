package com.youguocang.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.common.PageResult;
import com.youguocang.entity.Notification;
import com.youguocang.entity.Review;
import com.youguocang.entity.ReviewReply;
import com.youguocang.entity.Shop;
import com.youguocang.mapper.ReviewMapper;
import com.youguocang.mapper.ReviewReplyMapper;
import com.youguocang.mapper.ShopMapper;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端内容审核。
 *
 * <p>对应文档「评价管理模块」：用户评价审核、商家回复审核。
 * 两级审核都通过后，前台才展示评价与回复。
 */
@RestController
@RequestMapping("/api/admin/reviews")
public class AdminReviewController {

    private final ReviewMapper reviewMapper;
    private final ReviewReplyMapper reviewReplyMapper;
    private final OperationLogService operationLogService;
    private final ReviewViewEnricher reviewViewEnricher;
    private final ShopMapper shopMapper;
    private final com.youguocang.service.NotificationService notificationService;

    public AdminReviewController(ReviewMapper reviewMapper, ReviewReplyMapper reviewReplyMapper,
                                 OperationLogService operationLogService,
                                 ReviewViewEnricher reviewViewEnricher,
                                 ShopMapper shopMapper,
                                 com.youguocang.service.NotificationService notificationService) {
        this.reviewMapper = reviewMapper;
        this.reviewReplyMapper = reviewReplyMapper;
        this.operationLogService = operationLogService;
        this.reviewViewEnricher = reviewViewEnricher;
        this.shopMapper = shopMapper;
        this.notificationService = notificationService;
    }

    /** 评价列表，status 不传则全部。 */
    @GetMapping
    public ApiResult<PageResult<Review>> list(@RequestParam(required = false) Integer status,
                                              @RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size) {
        LambdaQueryWrapper<Review> wrapper = new LambdaQueryWrapper<Review>()
                .orderByAsc(Review::getStatus)
                .orderByDesc(Review::getCreatedAt);
        if (status != null) {
            wrapper.eq(Review::getStatus, status);
        }
        Page<Review> result = reviewMapper.selectPage(new Page<>(page, size), wrapper);
        reviewViewEnricher.enrich(result.getRecords());
        return ApiResult.ok(PageResult.of(result.getRecords(), result.getTotal(), page, size));
    }

    /** 审核用户评价。 */
    @PutMapping("/{id}/audit")
    public ApiResult<Void> audit(@PathVariable Long id, @RequestBody AuditRequest request) {
        Review review = reviewMapper.selectById(id);
        if (review == null) {
            throw new BizException(BizCode.NOT_FOUND, "评价不存在");
        }
        if (review.getStatus() != null && review.getStatus() != Review.STATUS_PENDING) {
            throw new BizException(BizCode.CONFLICT, "该评价已审核");
        }
        review.setStatus(request.approve() ? Review.STATUS_APPROVED : Review.STATUS_REJECTED);
        review.setAuditAdminId(UserContext.requireUserId());
        review.setAuditRemark(request.remark());
        review.setAuditedAt(LocalDateTime.now());
        reviewMapper.updateById(review);

        notificationService.notify(review.getUserId(), Notification.TYPE_SYSTEM,
                request.approve() ? "评价已通过审核" : "评价未通过审核",
                request.approve() ? "你的评价已通过审核，现在可以在商品页看到。"
                        : "你的评价未通过审核" + (request.remark() == null || request.remark().isBlank()
                        ? "。" : "：" + request.remark()),
                review.getId());

        operationLogService.record(request.approve() ? "REVIEW_APPROVE" : "REVIEW_REJECT",
                "评价#" + id, request.remark());
        return ApiResult.ok();
    }

    /** 商家回复列表，status 不传则全部。 */
    @GetMapping("/replies")
    public ApiResult<PageResult<Map<String, Object>>> replyList(@RequestParam(required = false) Integer status,
                                                                @RequestParam(defaultValue = "1") long page,
                                                                @RequestParam(defaultValue = "10") long size) {
        List<ReviewReply> all = reviewReplyMapper.selectList(new LambdaQueryWrapper<ReviewReply>()
                .eq(status != null, ReviewReply::getStatus, status)
                .orderByAsc(ReviewReply::getStatus)
                .orderByDesc(ReviewReply::getCreatedAt));

        long total = all.size();
        int from = (int) Math.min(Math.max((page - 1) * size, 0), total);
        int to = (int) Math.min(from + size, total);
        List<ReviewReply> pageReplies = new ArrayList<>(all.subList(from, to));

        Map<Long, Review> reviewById = new LinkedHashMap<>();
        Map<Long, String> shopByMerchant = new LinkedHashMap<>();
        if (!pageReplies.isEmpty()) {
            List<Long> reviewIds = pageReplies.stream().map(ReviewReply::getReviewId).distinct().toList();
            for (Review review : reviewMapper.selectBatchIds(reviewIds)) {
                reviewById.put(review.getId(), review);
            }
            reviewViewEnricher.enrich(new ArrayList<>(reviewById.values()));

            List<Long> merchantIds = pageReplies.stream().map(ReviewReply::getMerchantId).distinct().toList();
            if (!merchantIds.isEmpty()) {
                for (Shop shop : shopMapper.selectList(new LambdaQueryWrapper<Shop>()
                        .in(Shop::getMerchantId, merchantIds))) {
                    shopByMerchant.put(shop.getMerchantId(), shop.getShopName());
                }
            }
        }

        List<Map<String, Object>> rows = pageReplies.stream().map(reply -> {
            Review review = reviewById.get(reply.getReviewId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", reply.getId());
            row.put("reviewId", reply.getReviewId());
            row.put("content", reply.getContent());
            row.put("status", reply.getStatus());
            row.put("createdAt", reply.getCreatedAt());
            row.put("merchantId", reply.getMerchantId());
            row.put("shopName", shopByMerchant.getOrDefault(reply.getMerchantId(), "商家 " + reply.getMerchantId()));
            row.put("reviewContent", review == null ? "" : review.getContent());
            row.put("productName", review == null ? "" : review.getProductName());
            row.put("reviewScore", review == null ? null : review.getScore());
            return row;
        }).collect(Collectors.toList());

        return ApiResult.ok(PageResult.of(rows, total, page, size));
    }

    /** 审核商家回复。 */
    @PutMapping("/replies/{id}/audit")    public ApiResult<Void> auditReply(@PathVariable Long id, @RequestBody AuditRequest request) {
        ReviewReply reply = reviewReplyMapper.selectById(id);
        if (reply == null) {
            throw new BizException(BizCode.NOT_FOUND, "回复不存在");
        }
        if (reply.getStatus() != null && reply.getStatus() != ReviewReply.STATUS_PENDING) {
            throw new BizException(BizCode.CONFLICT, "该回复已审核");
        }
        reply.setStatus(request.approve() ? ReviewReply.STATUS_APPROVED : ReviewReply.STATUS_REJECTED);
        reply.setAuditedAt(LocalDateTime.now());
        reviewReplyMapper.updateById(reply);

        operationLogService.record(request.approve() ? "REPLY_APPROVE" : "REPLY_REJECT",
                "回复#" + id, request.remark());
        return ApiResult.ok();
    }

    /** 待审核数量，用于管理端角标。 */
    @GetMapping("/pending-count")
    public ApiResult<Long> pendingCount() {
        Long reviews = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getStatus, Review.STATUS_PENDING));
        Long replies = reviewReplyMapper.selectCount(new LambdaQueryWrapper<ReviewReply>()
                .eq(ReviewReply::getStatus, ReviewReply.STATUS_PENDING));
        return ApiResult.ok((reviews == null ? 0 : reviews) + (replies == null ? 0 : replies));
    }

    public record AuditRequest(boolean approve, String remark) {
    }
}
