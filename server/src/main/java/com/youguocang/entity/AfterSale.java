package com.youguocang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 售后申请（t_after_sale）。
 *
 * <p>状态流转：
 * 0 待商家处理 → 1 商家已同意 → 4 已完成
 * 0 → 2 商家已拒绝 →（买家申诉）3 平台介入中 → 4 已完成 / 2 商家已拒绝
 * 0 → 5 已撤销（买家主动撤销）
 */
@Data
@TableName("t_after_sale")
public class AfterSale {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_AGREED = 1;
    public static final int STATUS_REJECTED = 2;
    public static final int STATUS_ARBITRATING = 3;
    public static final int STATUS_DONE = 4;
    public static final int STATUS_CANCELLED = 5;

    public static final int TYPE_CANCEL = 1;
    public static final int TYPE_REFUND = 2;
    public static final int TYPE_RETURN = 3;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String afterSaleNo;
    private Long orderId;
    private Long orderItemId;
    private Long userId;
    private Long merchantId;
    /** 1 取消订单 2 退款 3 退货退款 */
    private Integer type;
    private String reason;
    private Integer status;
    private String merchantRemark;
    private Long adminId;
    private String adminRemark;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
