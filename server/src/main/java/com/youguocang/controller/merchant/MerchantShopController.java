package com.youguocang.controller.merchant;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.Shop;
import com.youguocang.mapper.ShopMapper;
import com.youguocang.security.UserContext;
import com.youguocang.service.OperationLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商家店铺信息：读取与更新自己的店铺资料。
 */
@RestController
@RequestMapping("/api/merchant/shop")
public class MerchantShopController {

    private final ShopMapper shopMapper;
    private final OperationLogService operationLogService;

    public MerchantShopController(ShopMapper shopMapper, OperationLogService operationLogService) {
        this.shopMapper = shopMapper;
        this.operationLogService = operationLogService;
    }

    public record ShopRequest(String shopName, String intro, String contact, Integer status) {
    }

    @GetMapping
    public ApiResult<Shop> get() {
        return ApiResult.ok(requireShop());
    }

    @PutMapping
    public ApiResult<Shop> update(@RequestBody ShopRequest request) {
        Shop shop = requireShop();
        if (request.shopName() == null || request.shopName().isBlank()) {
            throw new BizException(BizCode.BAD_REQUEST, "店铺名称不能为空");
        }
        String name = request.shopName().trim();
        if (name.length() > 50) {
            throw new BizException(BizCode.BAD_REQUEST, "店铺名称不能超过 50 个字符");
        }
        if (request.intro() != null && request.intro().length() > 255) {
            throw new BizException(BizCode.BAD_REQUEST, "店铺简介不能超过 255 个字符");
        }

        shop.setShopName(name);
        shop.setIntro(request.intro());
        shop.setContact(request.contact());
        if (request.status() != null) {
            shop.setStatus(request.status() == 0 ? 0 : 1);
        }
        shopMapper.updateById(shop);
        operationLogService.record("SHOP_UPDATE", "店铺#" + shop.getId(), "更新店铺信息：" + name);
        return ApiResult.ok(shop);
    }

    private Shop requireShop() {
        Long merchantId = UserContext.requireUserId();
        Shop shop = shopMapper.selectOne(new LambdaQueryWrapper<Shop>()
                .eq(Shop::getMerchantId, merchantId)
                .last("LIMIT 1"));
        if (shop == null) {
            throw new BizException(BizCode.NOT_FOUND, "店铺不存在");
        }
        return shop;
    }
}
