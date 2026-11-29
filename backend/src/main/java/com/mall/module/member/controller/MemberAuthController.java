package com.mall.module.member.controller;

import com.mall.common.Result;
import com.mall.module.auth.dto.LoginDTO;
import com.mall.module.auth.vo.LoginVO;
import com.mall.module.member.dto.MemberRegisterDTO;
import com.mall.module.member.entity.Member;
import com.mall.module.member.service.MemberAuthService;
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

/**
 * C 端会员认证接口
 */
@RestController
@RequestMapping("/api/mall/auth")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
public class MemberAuthController {

    private final MemberAuthService memberAuthService;

    @NoLogin
    @PreAuthorize("permitAll()")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto, HttpServletRequest request) {
        return Result.ok("登录成功", memberAuthService.login(dto, request));
    }

    @NoLogin
    @PreAuthorize("permitAll()")
    @PostMapping("/register")
    public Result<LoginVO> register(@Valid @RequestBody MemberRegisterDTO dto, HttpServletRequest request) {
        return Result.ok("注册成功", memberAuthService.register(dto, request));
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        memberAuthService.logout();
        return Result.ok("已安全退出", null);
    }

    @GetMapping("/info")
    public Result<Member> info() {
        return Result.ok(memberAuthService.currentMember());
    }

    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestParam(required = false) String nickname,
                                      @RequestParam(required = false) String phone,
                                      @RequestParam(required = false) String avatar) {
        memberAuthService.updateProfile(nickname, phone, avatar);
        return Result.ok();
    }
}
