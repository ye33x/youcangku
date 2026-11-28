package com.youguocang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.Notification;
import com.youguocang.mapper.NotificationMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 站内消息：写入与读取。业务动作（发货、售后处理、评价审核）会调用 {@link #notify}。
 */
@Service
public class NotificationService {

    private final NotificationMapper notificationMapper;

    public NotificationService(NotificationMapper notificationMapper) {
        this.notificationMapper = notificationMapper;
    }

    /** 给指定用户发一条消息 */
    public void notify(Long userId, int type, String title, String content, Long bizId) {
        if (userId == null) {
            return;
        }
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setBizId(bizId);
        n.setIsRead(0);
        notificationMapper.insert(n);
    }

    public List<Notification> list(Long userId) {
        return notificationMapper.selectList(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .orderByDesc(Notification::getId));
    }

    public long unreadCount(Long userId) {
        Long count = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getIsRead, 0));
        return count == null ? 0 : count;
    }

    public void markRead(Long userId, Long id) {
        Notification n = notificationMapper.selectById(id);
        if (n == null || !userId.equals(n.getUserId())) {
            throw new BizException(BizCode.NOT_FOUND, "消息不存在");
        }
        if (n.getIsRead() != null && n.getIsRead() == 1) {
            return;
        }
        n.setIsRead(1);
        notificationMapper.updateById(n);
    }

    public void markAllRead(Long userId) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getIsRead, 0)
                .set(Notification::getIsRead, 1));
    }
}
