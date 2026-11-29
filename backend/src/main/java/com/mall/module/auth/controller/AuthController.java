package com.mall.module.auth.controller;

import com.mall.common.Result;
import com.mall.module.auth.dto.LoginDTO;
import com.mall.module.auth.entity.SysUser;
import com.mall.module.auth.service.AuthService;
import com.mall.module.auth.service.RsaService;
import com.mall.module.auth.vo.LoginVO;
import com.mall.security.NoLogin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 登录认证接口
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RsaService rsaService;

    @NoLogin
    @GetMapping("/public-key")
    public Result<Map<String, String>> publicKey() {
        Map<String, String> data = new HashMap<>(1);
        data.put("publicKey", rsaService.getPublicKeyPem());
        return Result.ok(data);
    }

    @NoLogin
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto, HttpServletRequest request) {
        return Result.ok("登录成功", authService.login(dto, request));
    }

    @PostMapping("/logout")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok("已安全退出", null);
    }

    @GetMapping("/info")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<SysUser> info() {
        return Result.ok(authService.currentUser());
    }

    @PutMapping("/profile")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> updateProfile(@RequestParam(required = false) String nickname,
                                      @RequestParam(required = false) String avatar) {
        authService.updateProfile(nickname, avatar);
        return Result.ok();
    }
}
