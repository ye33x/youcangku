package com.youguocang.controller.publicapi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.entity.Category;
import com.youguocang.mapper.CategoryMapper;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 免登录的分类接口。
 *
 * <p>前端的分类筛选依赖这棵树；之前只建了表没有读取接口，
 * 前端只能用本地假分类，导致分类 ID 与数据库对不上。
 */
@RestController
@RequestMapping("/api/public/categories")
public class PublicCategoryController {

    private final CategoryMapper categoryMapper;

    public PublicCategoryController(CategoryMapper categoryMapper) {
        this.categoryMapper = categoryMapper;
    }

    /** 返回两级分类树：一级分类带 children。 */
    @GetMapping
    public ApiResult<List<Map<String, Object>>> tree() {
        List<Category> all = categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getStatus, 1)
                .orderByAsc(Category::getSort));

        List<Map<String, Object>> tops = all.stream()
                .filter(c -> c.getParentId() != null && c.getParentId() == 0L)
                .map(top -> {
                    List<Map<String, Object>> children = all.stream()
                            .filter(c -> c.getParentId() != null && c.getParentId().equals(top.getId()))
                            .map(this::brief)
                            .collect(Collectors.toList());
                    Map<String, Object> node = brief(top);
                    node.put("children", children);
                    return node;
                })
                .collect(Collectors.toList());
        return ApiResult.ok(tops);
    }

    private Map<String, Object> brief(Category c) {
        return new java.util.LinkedHashMap<>(Map.<String, Object>of(
                "id", c.getId(),
                "parentId", c.getParentId(),
                "name", c.getName(),
                "sort", c.getSort()));
    }
}
