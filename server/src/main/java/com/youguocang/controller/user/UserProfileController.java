package com.youguocang.controller.user;

import com.youguocang.common.ApiResult;
import com.youguocang.common.BizCode;
import com.youguocang.common.BizException;
import com.youguocang.entity.User;
import com.youguocang.mapper.UserMapper;
import com.youguocang.security.UserContext;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 买家基本资料：查看与修改昵称、邮箱。
 */
@RestController
@RequestMapping("/api/user/profile")
public class UserProfileController {

    private final UserMapper userMapper;

    public UserProfileController(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public record ProfileRequest(String nickname, String email) {
    }

    @GetMapping
    public ApiResult<Map<String, Object>> get() {
        return ApiResult.ok(toView(requireUser()));
    }

    @PutMapping
    public ApiResult<Map<String, Object>> update(@RequestBody ProfileRequest request) {
        User user = requireUser();
        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            if (nickname.isEmpty() || nickname.length() > 20) {
                throw new BizException(BizCode.BAD_REQUEST, "昵称需为 1-20 个字符");
            }
            user.setNickname(nickname);
        }
        if (request.email() != null) {
            String email = request.email().trim();
            if (!email.isEmpty() && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                throw new BizException(BizCode.BAD_REQUEST, "邮箱格式不正确");
            }
            user.setEmail(email.isEmpty() ? null : email);
        }
        userMapper.updateById(user);
        return ApiResult.ok(toView(user));
    }

    private User requireUser() {
        User user = userMapper.selectById(UserContext.requireUserId());
        if (user == null) {
            throw new BizException(BizCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    /** 不返回密码等敏感字段 */
    private Map<String, Object> toView(User user) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", user.getId());
        view.put("username", user.getUsername());
        view.put("phone", user.getPhone());
        view.put("nickname", user.getNickname());
        view.put("email", user.getEmail());
        view.put("avatar", user.getAvatar());
        return view;
    }
}
