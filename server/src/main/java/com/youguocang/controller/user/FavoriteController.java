package com.youguocang.controller.user;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.Favorite;
import com.youguocang.entity.Product;
import com.youguocang.mapper.FavoriteMapper;
import com.youguocang.mapper.ProductMapper;
import com.youguocang.security.UserContext;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商品收藏：列表、id 列表（用于判断是否已收藏）、收藏、取消收藏。
 */
@RestController
@RequestMapping("/api/user/favorites")
public class FavoriteController {

    private final FavoriteMapper favoriteMapper;
    private final ProductMapper productMapper;

    public FavoriteController(FavoriteMapper favoriteMapper, ProductMapper productMapper) {
        this.favoriteMapper = favoriteMapper;
        this.productMapper = productMapper;
    }

    /** 收藏的商品（含商品详情，按收藏时间倒序） */
    @GetMapping
    public ApiResult<List<Product>> list() {
        Long userId = UserContext.requireUserId();
        List<Favorite> favorites = favoriteMapper.selectList(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .orderByDesc(Favorite::getId));
        if (favorites.isEmpty()) {
            return ApiResult.ok(List.of());
        }
        List<Long> productIds = favorites.stream().map(Favorite::getProductId).toList();
        Map<Long, Product> productById = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        List<Product> result = productIds.stream()
                .map(productById::get)
                .filter(java.util.Objects::nonNull)
                .toList();
        return ApiResult.ok(result);
    }

    /** 只要 id，前端判断红心状态用 */
    @GetMapping("/ids")
    public ApiResult<List<Long>> ids() {
        return ApiResult.ok(favoriteMapper.selectList(new LambdaQueryWrapper<Favorite>()
                        .eq(Favorite::getUserId, UserContext.requireUserId()))
                .stream().map(Favorite::getProductId).toList());
    }

    @PostMapping("/{productId}")
    public ApiResult<Void> add(@PathVariable Long productId) {
        Long userId = UserContext.requireUserId();
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BizException(BizCode.NOT_FOUND, "商品不存在或已下架");
        }
        Long exists = favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getProductId, productId));
        if (exists == null || exists == 0) {
            Favorite favorite = new Favorite();
            favorite.setUserId(userId);
            favorite.setProductId(productId);
            favoriteMapper.insert(favorite);
        }
        return ApiResult.ok(null);
    }

    @DeleteMapping("/{productId}")
    public ApiResult<Void> remove(@PathVariable Long productId) {
        favoriteMapper.delete(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, UserContext.requireUserId())
                .eq(Favorite::getProductId, productId));
        return ApiResult.ok(null);
    }
}
