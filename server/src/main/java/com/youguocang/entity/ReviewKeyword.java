package com.youguocang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 评价敏感关键词（t_review_keyword）。
 *
 * <p>提交评价时先扫这个库：命中 → 待人工复核；未命中 → 自动通过。
 */
@Data
@TableName("t_review_keyword")
public class ReviewKeyword {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String word;
    /** 1 启用 0 停用 */
    private Integer enabled;
    /** 累计命中次数 */
    private Integer hitCount;
    private LocalDateTime createdAt;
}
