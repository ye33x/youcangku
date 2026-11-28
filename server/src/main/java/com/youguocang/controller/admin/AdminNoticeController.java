package com.youguocang.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.Notice;
import com.youguocang.mapper.NoticeMapper;
import com.youguocang.security.UserContext;
import com.youguocang.service.OperationLogService;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台公告管理（管理端）。
 *
 * <p>status：0 已下架 / 1 已发布。用户端只看到已发布的公告。
 */
@RestController
@RequestMapping("/api/admin/notices")
public class AdminNoticeController {

    private final NoticeMapper noticeMapper;
    private final OperationLogService operationLogService;

    public AdminNoticeController(NoticeMapper noticeMapper, OperationLogService operationLogService) {
        this.noticeMapper = noticeMapper;
        this.operationLogService = operationLogService;
    }

    public record NoticeRequest(String title, String content, Integer status) {
    }

    @GetMapping
    public ApiResult<List<Notice>> list(@RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<Notice> wrapper = new LambdaQueryWrapper<Notice>()
                .orderByDesc(Notice::getStatus)
                .orderByDesc(Notice::getCreatedAt);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(Notice::getTitle, keyword.trim());
        }
        return ApiResult.ok(noticeMapper.selectList(wrapper));
    }

    @PostMapping
    public ApiResult<Notice> create(@RequestBody NoticeRequest request) {
        validate(request);
        Notice notice = new Notice();
        notice.setTitle(request.title().trim());
        notice.setContent(request.content().trim());
        notice.setStatus(request.status() == null || request.status() == 0 ? 0 : 1);
        notice.setPublisherId(UserContext.requireUserId());
        noticeMapper.insert(notice);
        operationLogService.record("NOTICE_CREATE", "公告#" + notice.getId(), "发布公告：" + notice.getTitle());
        return ApiResult.ok(notice);
    }

    @PutMapping("/{id}")
    public ApiResult<Notice> update(@PathVariable Long id, @RequestBody NoticeRequest request) {
        Notice notice = requireExists(id);
        validate(request);
        notice.setTitle(request.title().trim());
        notice.setContent(request.content().trim());
        if (request.status() != null) {
            notice.setStatus(request.status() == 0 ? 0 : 1);
        }
        noticeMapper.updateById(notice);
        operationLogService.record("NOTICE_UPDATE", "公告#" + id, "编辑公告：" + notice.getTitle());
        return ApiResult.ok(notice);
    }

    /** 上下架：已发布 ↔ 已下架 */
    @PutMapping("/{id}/status")
    public ApiResult<Void> toggleStatus(@PathVariable Long id) {
        Notice notice = requireExists(id);
        int next = notice.getStatus() != null && notice.getStatus() == 1 ? 0 : 1;
        noticeMapper.update(null, new LambdaUpdateWrapper<Notice>()
                .eq(Notice::getId, id)
                .set(Notice::getStatus, next));
        operationLogService.record("NOTICE_UPDATE", "公告#" + id,
                (next == 1 ? "发布" : "下架") + "公告：" + notice.getTitle());
        return ApiResult.ok(null);
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        Notice notice = requireExists(id);
        noticeMapper.deleteById(id);
        operationLogService.record("NOTICE_DELETE", "公告#" + id, "删除公告：" + notice.getTitle());
        return ApiResult.ok(null);
    }

    private Notice requireExists(Long id) {
        Notice notice = noticeMapper.selectById(id);
        if (notice == null) {
            throw new BizException(BizCode.NOT_FOUND, "公告不存在");
        }
        return notice;
    }

    private void validate(NoticeRequest request) {
        if (request.title() == null || request.title().isBlank()) {
            throw new BizException(BizCode.BAD_REQUEST, "请填写公告标题");
        }
        if (request.title().trim().length() > 128) {
            throw new BizException(BizCode.BAD_REQUEST, "标题不能超过 128 个字符");
        }
        if (request.content() == null || request.content().isBlank()) {
            throw new BizException(BizCode.BAD_REQUEST, "请填写公告内容");
        }
    }
}
