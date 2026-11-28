package com.youguocang.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.common.PageResult;
import com.youguocang.entity.Merchant;
import com.youguocang.entity.Shop;
import com.youguocang.entity.User;
import com.youguocang.mapper.MerchantMapper;
import com.youguocang.mapper.ShopMapper;
import com.youguocang.mapper.UserMapper;
import com.youguocang.service.OperationLogService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 账号管理（管理端）：用户与商家账号的查询与启停。
 *
 * <p>type 取 USER 或 MERCHANT。status：0 禁用 / 1 正常。
 */
@RestController
@RequestMapping("/api/admin/accounts")
public class AdminAccountController {

    private final UserMapper userMapper;
    private final MerchantMapper merchantMapper;
    private final ShopMapper shopMapper;
    private final OperationLogService operationLogService;

    public AdminAccountController(UserMapper userMapper, MerchantMapper merchantMapper,
                                  ShopMapper shopMapper, OperationLogService operationLogService) {
        this.userMapper = userMapper;
        this.merchantMapper = merchantMapper;
        this.shopMapper = shopMapper;
        this.operationLogService = operationLogService;
    }

    @GetMapping
    public ApiResult<PageResult<Map<String, Object>>> list(@RequestParam(defaultValue = "USER") String type,
                                                           @RequestParam(required = false) String keyword,
                                                           @RequestParam(defaultValue = "1") long page,
                                                           @RequestParam(defaultValue = "10") long size) {
        boolean merchant = "MERCHANT".equalsIgnoreCase(type);
        List<Map<String, Object>> rows;

        if (merchant) {
            LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<Merchant>()
                    .orderByDesc(Merchant::getCreatedAt);
            if (keyword != null && !keyword.isBlank()) {
                String kw = keyword.trim();
                wrapper.and(w -> w.like(Merchant::getUsername, kw).or().like(Merchant::getPhone, kw));
            }
            List<Merchant> merchants = merchantMapper.selectList(wrapper);
            List<Long> ids = merchants.stream().map(Merchant::getId).toList();
            Map<Long, String> shopNameById = ids.isEmpty() ? Map.of()
                    : shopMapper.selectList(new LambdaQueryWrapper<Shop>().in(Shop::getMerchantId, ids))
                            .stream()
                            .collect(Collectors.toMap(Shop::getMerchantId, Shop::getShopName, (a, b) -> a));
            rows = merchants.stream().map(m -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", m.getId());
                row.put("username", m.getUsername());
                row.put("phone", m.getPhone());
                row.put("shopName", shopNameById.getOrDefault(m.getId(), m.getUsername()));
                row.put("status", m.getStatus());
                row.put("createdAt", m.getCreatedAt());
                return row;
            }).collect(Collectors.toList());
        } else {
            LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                    .orderByDesc(User::getCreatedAt);
            if (keyword != null && !keyword.isBlank()) {
                String kw = keyword.trim();
                wrapper.and(w -> w.like(User::getUsername, kw).or().like(User::getPhone, kw)
                        .or().like(User::getNickname, kw));
            }
            rows = userMapper.selectList(wrapper).stream().map(u -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", u.getId());
                row.put("username", u.getUsername());
                row.put("phone", u.getPhone());
                row.put("nickname", u.getNickname());
                row.put("status", u.getStatus());
                row.put("createdAt", u.getCreatedAt());
                return row;
            }).collect(Collectors.toList());
        }

        long total = rows.size();
        int from = (int) Math.min(Math.max((page - 1) * size, 0), total);
        int to = (int) Math.min(from + size, total);
        List<Map<String, Object>> pageRows = new ArrayList<>(rows.subList(from, to));
        return ApiResult.ok(PageResult.of(pageRows, total, page, size));
    }

    /** 启停账号 */
    @PutMapping("/{type}/{id}/status")
    public ApiResult<Void> toggleStatus(@PathVariable String type, @PathVariable Long id,
                                        @RequestParam Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(BizCode.BAD_REQUEST, "状态值只能是 0 或 1");
        }
        if ("MERCHANT".equalsIgnoreCase(type)) {
            Merchant merchant = merchantMapper.selectById(id);
            if (merchant == null) {
                throw new BizException(BizCode.NOT_FOUND, "商家不存在");
            }
            merchantMapper.update(null, new LambdaUpdateWrapper<Merchant>()
                    .eq(Merchant::getId, id).set(Merchant::getStatus, status));
            operationLogService.record("ACCOUNT_UPDATE", "商家#" + id,
                    (status == 1 ? "启用" : "禁用") + "商家账号：" + merchant.getUsername());
        } else {
            User user = userMapper.selectById(id);
            if (user == null) {
                throw new BizException(BizCode.NOT_FOUND, "用户不存在");
            }
            userMapper.update(null, new LambdaUpdateWrapper<User>()
                    .eq(User::getId, id).set(User::getStatus, status));
            operationLogService.record("ACCOUNT_UPDATE", "用户#" + id,
                    (status == 1 ? "启用" : "禁用") + "用户账号：" + user.getUsername());
        }
        return ApiResult.ok(null);
    }
}
