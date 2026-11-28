package com.youguocang.controller.publicapi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.entity.Notice;
import com.youguocang.mapper.NoticeMapper;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端公告列表：只返回已发布（status=1）的公告。
 */
@RestController
@RequestMapping("/api/public/notices")
public class PublicNoticeController {

    private final NoticeMapper noticeMapper;

    public PublicNoticeController(NoticeMapper noticeMapper) {
        this.noticeMapper = noticeMapper;
    }

    @GetMapping
    public ApiResult<List<Notice>> list() {
        return ApiResult.ok(noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .eq(Notice::getStatus, 1)
                .orderByDesc(Notice::getCreatedAt)));
    }
}
