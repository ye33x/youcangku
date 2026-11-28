package com.youguocang.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.ReviewKeyword;
import com.youguocang.mapper.ReviewKeywordMapper;
import com.youguocang.service.OperationLogService;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 评价关键词库管理（管理端）。
 *
 * <p>关键词用于评价提交时的自动审核：命中任一启用词 → 待人工复核。
 */
@RestController
@RequestMapping("/api/admin/reviews/keywords")
public class AdminKeywordController {

    private final ReviewKeywordMapper keywordMapper;
    private final OperationLogService operationLogService;

    public AdminKeywordController(ReviewKeywordMapper keywordMapper, OperationLogService operationLogService) {
        this.keywordMapper = keywordMapper;
        this.operationLogService = operationLogService;
    }

    public record KeywordRequest(String word, Boolean enabled) {
    }

    @GetMapping
    public ApiResult<List<ReviewKeyword>> list() {
        List<ReviewKeyword> list = keywordMapper.selectList(
                new LambdaQueryWrapper<ReviewKeyword>().orderByDesc(ReviewKeyword::getHitCount)
                        .orderByAsc(ReviewKeyword::getId));
        return ApiResult.ok(list);
    }

    @PostMapping
    public ApiResult<ReviewKeyword> create(@RequestBody KeywordRequest request) {
        String word = normalize(request.word());
        if (word.isEmpty()) {
            throw new BizException(BizCode.BAD_REQUEST, "关键词不能为空");
        }
        Long exists = keywordMapper.selectCount(
                new LambdaQueryWrapper<ReviewKeyword>().eq(ReviewKeyword::getWord, word));
        if (exists != null && exists > 0) {
            throw new BizException(BizCode.CONFLICT, "关键词已存在：" + word);
        }

        ReviewKeyword keyword = new ReviewKeyword();
        keyword.setWord(word);
        keyword.setEnabled(Boolean.FALSE.equals(request.enabled()) ? 0 : 1);
        keyword.setHitCount(0);
        keywordMapper.insert(keyword);
        operationLogService.record("KEYWORD_ADD", "关键词#" + keyword.getId(), "新增关键词：" + word);
        return ApiResult.ok(keyword);
    }

    @PutMapping("/{id}")
    public ApiResult<ReviewKeyword> update(@PathVariable Long id, @RequestBody KeywordRequest request) {
        ReviewKeyword keyword = requireExists(id);
        if (request.word() != null) {
            String word = normalize(request.word());
            if (word.isEmpty()) {
                throw new BizException(BizCode.BAD_REQUEST, "关键词不能为空");
            }
            Long exists = keywordMapper.selectCount(new LambdaQueryWrapper<ReviewKeyword>()
                    .eq(ReviewKeyword::getWord, word)
                    .ne(ReviewKeyword::getId, id));
            if (exists != null && exists > 0) {
                throw new BizException(BizCode.CONFLICT, "关键词已存在：" + word);
            }
            keyword.setWord(word);
        }
        if (request.enabled() != null) {
            keyword.setEnabled(request.enabled() ? 1 : 0);
        }
        keywordMapper.updateById(keyword);
        operationLogService.record("KEYWORD_UPDATE", "关键词#" + id,
                (keyword.getEnabled() == 1 ? "启用" : "停用") + "关键词：" + keyword.getWord());
        return ApiResult.ok(keyword);
    }

    /** 单独切换启用状态，供列表里的开关使用 */
    @PutMapping("/{id}/enabled")
    public ApiResult<Void> toggle(@PathVariable Long id) {
        ReviewKeyword keyword = requireExists(id);
        int next = keyword.getEnabled() != null && keyword.getEnabled() == 1 ? 0 : 1;
        keywordMapper.update(null, new LambdaUpdateWrapper<ReviewKeyword>()
                .eq(ReviewKeyword::getId, id)
                .set(ReviewKeyword::getEnabled, next));
        operationLogService.record("KEYWORD_UPDATE", "关键词#" + id,
                (next == 1 ? "启用" : "停用") + "关键词：" + keyword.getWord());
        return ApiResult.ok(null);
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        ReviewKeyword keyword = requireExists(id);
        keywordMapper.deleteById(id);
        operationLogService.record("KEYWORD_DELETE", "关键词#" + id, "删除关键词：" + keyword.getWord());
        return ApiResult.ok(null);
    }

    private ReviewKeyword requireExists(Long id) {
        ReviewKeyword keyword = keywordMapper.selectById(id);
        if (keyword == null) {
            throw new BizException(BizCode.NOT_FOUND, "关键词不存在");
        }
        return keyword;
    }

    private String normalize(String word) {
        if (word == null) {
            return "";
        }
        String trimmed = word.trim();
        if (trimmed.length() > 64) {
            throw new BizException(BizCode.BAD_REQUEST, "关键词不能超过 64 个字符");
        }
        return trimmed;
    }
}
