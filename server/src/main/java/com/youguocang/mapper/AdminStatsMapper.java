package com.youguocang.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 平台总览统计（管理端）。原生 SQL 需手写逻辑删除条件。
 */
@Mapper
public interface AdminStatsMapper {

    @Select("SELECT COUNT(*) FROM t_merchant WHERE deleted = 0")
    int merchantCount();

    @Select("SELECT COUNT(*) FROM t_user WHERE deleted = 0")
    int userCount();

    @Select("SELECT COUNT(*) FROM t_product WHERE deleted = 0")
    int productCount();

    @Select("SELECT COUNT(*) FROM t_product WHERE deleted = 0 AND status = 1")
    int onSaleCount();

    @Select("SELECT COUNT(*) FROM t_review WHERE deleted = 0 AND status = 0")
    int pendingReviewCount();

    @Select("SELECT COUNT(*) FROM t_review_reply WHERE status = 0")
    int pendingReplyCount();

    @Select("SELECT COUNT(*) FROM t_after_sale WHERE status = 0")
    int pendingAfterSaleCount();

    @Select("SELECT COUNT(*) FROM t_order WHERE deleted = 0 AND DATE(created_at) = CURDATE()")
    int todayOrderCount();

    @Select("SELECT IFNULL(SUM(pay_amount), 0) FROM t_order WHERE deleted = 0 "
            + "AND status IN (1, 2, 3) AND DATE(created_at) = CURDATE()")
    BigDecimal todaySales();

    @Select("SELECT IFNULL(SUM(pay_amount), 0) FROM t_order WHERE deleted = 0 AND status IN (1, 2, 3)")
    BigDecimal totalSales();

    /** 按一级分类汇总商品累计销量，用于结构分布图 */
    @Select("SELECT pc.name AS name, SUM(p.sales_count) AS sales "
            + "FROM t_product p "
            + "JOIN t_category c ON c.id = p.category_id "
            + "JOIN t_category pc ON pc.id = IF(c.parent_id = 0, c.id, c.parent_id) "
            + "WHERE p.deleted = 0 GROUP BY pc.name ORDER BY sales DESC")
    List<Map<String, Object>> categorySales();
}
