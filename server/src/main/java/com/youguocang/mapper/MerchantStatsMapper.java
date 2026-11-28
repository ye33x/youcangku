package com.youguocang.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 商家工作台统计查询。
 *
 * <p>全部用聚合 SQL 直接算，避免把订单拉回内存再统计。
 * 注意原生 SQL 不会自动追加逻辑删除条件，这里手写 deleted = 0。
 */
@Mapper
public interface MerchantStatsMapper {

    /** 今日订单数（全部状态） */
    @Select("SELECT COUNT(*) FROM t_order WHERE merchant_id = #{mid} AND deleted = 0 "
            + "AND DATE(created_at) = CURDATE()")
    int todayOrderCount(@Param("mid") Long merchantId);

    /** 今日成交额（已付款及之后的状态） */
    @Select("SELECT IFNULL(SUM(pay_amount), 0) FROM t_order WHERE merchant_id = #{mid} AND deleted = 0 "
            + "AND status IN (1, 2, 3) AND DATE(created_at) = CURDATE()")
    BigDecimal todaySales(@Param("mid") Long merchantId);

    @Select("SELECT COUNT(*) FROM t_order WHERE merchant_id = #{mid} AND deleted = 0")
    int totalOrderCount(@Param("mid") Long merchantId);

    @Select("SELECT IFNULL(SUM(pay_amount), 0) FROM t_order WHERE merchant_id = #{mid} AND deleted = 0 "
            + "AND status IN (1, 2, 3)")
    BigDecimal totalSales(@Param("mid") Long merchantId);

    @Select("SELECT COUNT(*) FROM t_product WHERE merchant_id = #{mid} AND deleted = 0")
    int productCount(@Param("mid") Long merchantId);

    @Select("SELECT COUNT(*) FROM t_product WHERE merchant_id = #{mid} AND deleted = 0 AND status = 1")
    int onSaleCount(@Param("mid") Long merchantId);

    /** 库存告急（<= 10）的商品数 */
    @Select("SELECT COUNT(*) FROM t_product WHERE merchant_id = #{mid} AND deleted = 0 AND stock <= 10")
    int lowStockCount(@Param("mid") Long merchantId);

    @Select("SELECT COUNT(*) FROM t_order WHERE merchant_id = #{mid} AND deleted = 0 AND status = 1")
    int pendingShipCount(@Param("mid") Long merchantId);

    @Select("SELECT COUNT(*) FROM t_after_sale WHERE merchant_id = #{mid} AND status = 0")
    int pendingAfterSaleCount(@Param("mid") Long merchantId);

    /** 该商家名下待人工复核的评价 */
    @Select("SELECT COUNT(*) FROM t_review WHERE merchant_id = #{mid} AND deleted = 0 AND status = 0")
    int pendingReviewCount(@Param("mid") Long merchantId);

    /** 近 6 个月成交额，按月聚合；没有数据的月份由 service 补 0 */
    @Select("SELECT DATE_FORMAT(created_at, '%Y-%m') AS ym, IFNULL(SUM(pay_amount), 0) AS amount "
            + "FROM t_order WHERE merchant_id = #{mid} AND deleted = 0 AND status IN (1, 2, 3) "
            + "AND created_at >= DATE_SUB(DATE_FORMAT(CURDATE(), '%Y-%m-01'), INTERVAL 5 MONTH) "
            + "GROUP BY ym ORDER BY ym")
    List<Map<String, Object>> monthlySales(@Param("mid") Long merchantId);

    /** 热销 Top N：按销量聚合 */
    @Select("SELECT oi.product_id AS productId, oi.product_name AS name, "
            + "SUM(oi.quantity) AS sales, IFNULL(SUM(oi.amount), 0) AS amount, "
            + "MAX(p.stock) AS stock, MAX(oi.price) AS price, MAX(p.origin_place) AS originPlace "
            + "FROM t_order_item oi "
            + "JOIN t_order o ON o.id = oi.order_id "
            + "LEFT JOIN t_product p ON p.id = oi.product_id AND p.deleted = 0 "
            + "WHERE o.merchant_id = #{mid} AND o.deleted = 0 AND o.status IN (1, 2, 3) "
            + "GROUP BY oi.product_id, oi.product_name ORDER BY sales DESC LIMIT #{limit}")
    List<Map<String, Object>> topProducts(@Param("mid") Long merchantId, @Param("limit") int limit);
}
