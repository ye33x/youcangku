package com.youguocang.controller.user;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.Address;
import com.youguocang.mapper.AddressMapper;
import com.youguocang.security.UserContext;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户收货地址。
 *
 * <p>规则：
 * <ul>
 *   <li>每个用户最多 10 个地址</li>
 *   <li>第一个地址自动设为默认</li>
 *   <li>设为默认时清除其它地址的默认标记</li>
 *   <li>删除默认地址后，把剩下的最新一条设为默认</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/user/addresses")
public class AddressController {

    private static final int MAX_ADDRESS = 10;

    private final AddressMapper addressMapper;

    public AddressController(AddressMapper addressMapper) {
        this.addressMapper = addressMapper;
    }

    public record AddressRequest(String receiver, String phone, String province, String city,
                                 String district, String detail, Boolean isDefault) {
    }

    @GetMapping
    public ApiResult<List<Address>> list() {
        List<Address> list = addressMapper.selectList(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, UserContext.requireUserId())
                .orderByDesc(Address::getIsDefault)
                .orderByDesc(Address::getUpdatedAt));
        return ApiResult.ok(list);
    }

    @PostMapping
    public ApiResult<Address> create(@RequestBody AddressRequest request) {
        Long userId = UserContext.requireUserId();
        validate(request);

        long count = addressMapper.selectCount(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId));
        if (count >= MAX_ADDRESS) {
            throw new BizException(BizCode.CONFLICT, "最多只能保存 " + MAX_ADDRESS + " 个收货地址");
        }

        Address address = new Address();
        address.setUserId(userId);
        applyRequest(address, request);
        // 第一个地址自动设为默认
        boolean makeDefault = Boolean.TRUE.equals(request.isDefault()) || count == 0;
        address.setIsDefault(makeDefault ? 1 : 0);
        if (makeDefault) {
            clearDefault(userId);
        }
        addressMapper.insert(address);
        return ApiResult.ok(address);
    }

    @PutMapping("/{id}")
    public ApiResult<Address> update(@PathVariable Long id, @RequestBody AddressRequest request) {
        Long userId = UserContext.requireUserId();
        validate(request);
        Address address = requireOwned(userId, id);

        applyRequest(address, request);
        if (Boolean.TRUE.equals(request.isDefault())) {
            clearDefault(userId);
            address.setIsDefault(1);
        }
        addressMapper.updateById(address);
        return ApiResult.ok(address);
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        Long userId = UserContext.requireUserId();
        Address address = requireOwned(userId, id);
        addressMapper.deleteById(address.getId());

        // 删掉的是默认地址时，把剩下的最新一条设为默认
        if (address.getIsDefault() != null && address.getIsDefault() == 1) {
            List<Address> rest = addressMapper.selectList(new LambdaQueryWrapper<Address>()
                    .eq(Address::getUserId, userId)
                    .orderByDesc(Address::getUpdatedAt));
            if (!rest.isEmpty()) {
                Address next = rest.get(0);
                next.setIsDefault(1);
                addressMapper.updateById(next);
            }
        }
        return ApiResult.ok(null);
    }

    @PutMapping("/{id}/default")
    public ApiResult<Void> setDefault(@PathVariable Long id) {
        Long userId = UserContext.requireUserId();
        Address address = requireOwned(userId, id);
        clearDefault(userId);
        address.setIsDefault(1);
        addressMapper.updateById(address);
        return ApiResult.ok(null);
    }

    private void clearDefault(Long userId) {
        addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                .eq(Address::getUserId, userId)
                .set(Address::getIsDefault, 0));
    }

    private Address requireOwned(Long userId, Long id) {
        Address address = addressMapper.selectById(id);
        if (address == null || !userId.equals(address.getUserId())) {
            throw new BizException(BizCode.NOT_FOUND, "收货地址不存在");
        }
        return address;
    }

    private void validate(AddressRequest request) {
        if (isBlank(request.receiver())) {
            throw new BizException(BizCode.BAD_REQUEST, "请填写收货人");
        }
        if (isBlank(request.phone()) || !request.phone().matches("^1[3-9]\\d{9}$")) {
            throw new BizException(BizCode.BAD_REQUEST, "手机号格式不正确");
        }
        if (isBlank(request.province()) || isBlank(request.city()) || isBlank(request.district())
                || isBlank(request.detail())) {
            throw new BizException(BizCode.BAD_REQUEST, "请填写完整的省市区与详细地址");
        }
    }

    private void applyRequest(Address address, AddressRequest request) {
        address.setReceiver(request.receiver().trim());
        address.setPhone(request.phone().trim());
        address.setProvince(request.province().trim());
        address.setCity(request.city().trim());
        address.setDistrict(request.district().trim());
        address.setDetail(request.detail().trim());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
