package com.youguocang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 站内消息（t_notification）。
 */
@Data
@TableName("t_notification")
public class Notification {

    public static final int TYPE_ORDER = 1;
    public static final int TYPE_SYSTEM = 2;
    public static final int TYPE_AFTER_SALE = 3;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    /** 1 订单通知 2 系统通知 3 售后通知 */
    private Integer type;
    private String title;
    private String content;
    /** 关联业务 ID（订单/售后） */
    private Long bizId;
    private Integer isRead;
    private LocalDateTime createdAt;
}
