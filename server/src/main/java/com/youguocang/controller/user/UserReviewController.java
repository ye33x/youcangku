package com.youguocang.controller.user;

import com.youguocang.common.ApiResult;
import com.youguocang.security.UserContext;
import com.youguocang.service.OperationLogService;
import com.youguocang.service.ReviewService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户提交商品评价。
 *
 * <p>提交后由关键词库自动审核：未命中直接通过，命中转人工复核。
 */
@RestController
@RequestMapping("/api/user/reviews")
public class UserReviewController {

    private final ReviewService reviewService;
    private final OperationLogService operationLogService;

    public UserReviewController(ReviewService reviewService, OperationLogService operationLogService) {
        this.reviewService = reviewService;
        this.operationLogService = operationLogService;
    }

    @PostMapping
    public ApiResult<ReviewService.SubmitResult> submit(@RequestBody ReviewService.SubmitRequest request) {
        ReviewService.SubmitResult result = reviewService.submit(UserContext.requireUserId(), request);
        String action = result.hitKeywords().isEmpty() ? "REVIEW_AUTO_PASS" : "REVIEW_TO_MANUAL";
        operationLogService.record(action, "评价#" + result.review().getId(),
                result.hitKeywords().isEmpty() ? "关键词未命中，自动通过"
                        : "命中关键词：" + String.join("、", result.hitKeywords()));
        return ApiResult.ok(result);
    }
}
