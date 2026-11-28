package com.youguocang.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.Category;
import com.youguocang.entity.Product;
import com.youguocang.mapper.CategoryMapper;
import com.youguocang.mapper.ProductMapper;
import com.youguocang.service.OperationLogService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商品分类管理（管理端）。
 *
 * <p>两级结构：parentId=0 为一级分类，其余挂在父分类下。
 * 删除前检查是否还有子分类或关联商品，避免出现孤儿数据。
 */
@RestController
@RequestMapping("/api/admin/categories")
public class AdminCategoryController {

    private final CategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final OperationLogService operationLogService;

    public AdminCategoryController(CategoryMapper categoryMapper, ProductMapper productMapper,
                                   OperationLogService operationLogService) {
        this.categoryMapper = categoryMapper;
        this.productMapper = productMapper;
        this.operationLogService = operationLogService;
    }

    public record CategoryRequest(Long parentId, String name, Integer sort, Integer status) {
    }

    @GetMapping
    public ApiResult<List<Map<String, Object>>> tree() {
        List<Category> all = categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .orderByAsc(Category::getSort)
                .orderByAsc(Category::getId));

        List<Map<String, Object>> tops = new ArrayList<>();
        for (Category top : all) {
            if (top.getParentId() == null || top.getParentId() != 0L) {
                continue;
            }
            Map<String, Object> node = toNode(top);
            List<Map<String, Object>> children = all.stream()
                    .filter(c -> c.getParentId() != null && c.getParentId().equals(top.getId()))
                    .map(this::toNode)
                    .collect(Collectors.toList());
            node.put("children", children);
            tops.add(node);
        }
        return ApiResult.ok(tops);
    }

    @PostMapping
    public ApiResult<Category> create(@RequestBody CategoryRequest request) {
        String name = validateName(request.name());
        Long parentId = request.parentId() == null ? 0L : request.parentId();
        if (parentId != 0L) {
            Category parent = categoryMapper.selectById(parentId);
            if (parent == null) {
                throw new BizException(BizCode.NOT_FOUND, "父分类不存在");
            }
            if (parent.getParentId() != null && parent.getParentId() != 0L) {
                throw new BizException(BizCode.BAD_REQUEST, "只支持两级分类");
            }
        }
        ensureNameUnique(parentId, name, null);

        Category category = new Category();
        category.setParentId(parentId);
        category.setName(name);
        category.setSort(request.sort() == null ? 0 : request.sort());
        category.setStatus(request.status() == null || request.status() == 0 ? 0 : 1);
        categoryMapper.insert(category);
        operationLogService.record("CATEGORY_CREATE", "分类#" + category.getId(), "新增分类：" + name);
        return ApiResult.ok(category);
    }

    @PutMapping("/{id}")
    public ApiResult<Category> update(@PathVariable Long id, @RequestBody CategoryRequest request) {
        Category category = requireExists(id);
        String name = validateName(request.name());
        ensureNameUnique(category.getParentId(), name, id);

        category.setName(name);
        if (request.sort() != null) {
            category.setSort(request.sort());
        }
        if (request.status() != null) {
            category.setStatus(request.status() == 0 ? 0 : 1);
        }
        categoryMapper.updateById(category);
        operationLogService.record("CATEGORY_UPDATE", "分类#" + id, "编辑分类：" + name);
        return ApiResult.ok(category);
    }

    /** 启停分类：停用后前台分类树与商品筛选不再返回 */
    @PutMapping("/{id}/status")
    public ApiResult<Void> toggleStatus(@PathVariable Long id) {
        Category category = requireExists(id);
        int next = category.getStatus() != null && category.getStatus() == 1 ? 0 : 1;
        categoryMapper.update(null, new LambdaUpdateWrapper<Category>()
                .eq(Category::getId, id)
                .set(Category::getStatus, next));
        operationLogService.record("CATEGORY_UPDATE", "分类#" + id,
                (next == 1 ? "启用" : "停用") + "分类：" + category.getName());
        return ApiResult.ok(null);
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        Category category = requireExists(id);

        Long children = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
                .eq(Category::getParentId, id));
        if (children != null && children > 0) {
            throw new BizException(BizCode.CONFLICT, "该分类下还有子分类，请先删除子分类");
        }
        Long products = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getCategoryId, id));
        if (products != null && products > 0) {
            throw new BizException(BizCode.CONFLICT, "该分类下还有 " + products + " 件商品，无法删除");
        }

        categoryMapper.deleteById(id);
        operationLogService.record("CATEGORY_DELETE", "分类#" + id, "删除分类：" + category.getName());
        return ApiResult.ok(null);
    }

    private Category requireExists(Long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(BizCode.NOT_FOUND, "分类不存在");
        }
        return category;
    }

    private String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new BizException(BizCode.BAD_REQUEST, "请填写分类名称");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 20) {
            throw new BizException(BizCode.BAD_REQUEST, "分类名称不能超过 20 个字符");
        }
        return trimmed;
    }

    private void ensureNameUnique(Long parentId, String name, Long excludeId) {
        LambdaQueryWrapper<Category> wrapper = new LambdaQueryWrapper<Category>()
                .eq(Category::getParentId, parentId == null ? 0L : parentId)
                .eq(Category::getName, name);
        if (excludeId != null) {
            wrapper.ne(Category::getId, excludeId);
        }
        Long exists = categoryMapper.selectCount(wrapper);
        if (exists != null && exists > 0) {
            throw new BizException(BizCode.CONFLICT, "同级下已存在同名分类：" + name);
        }
    }

    private Map<String, Object> toNode(Category category) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", category.getId());
        node.put("parentId", category.getParentId());
        node.put("name", category.getName());
        node.put("sort", category.getSort());
        node.put("status", category.getStatus());
        return node;
    }
}
