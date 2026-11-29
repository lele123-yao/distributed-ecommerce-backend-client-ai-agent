package com.mall.module.member.controller;

import com.mall.common.Result;
import com.mall.module.member.entity.MemberAddress;
import com.mall.module.member.service.MemberAddressService;
import com.mall.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * C 端收货地址管理
 */
@RestController
@RequestMapping("/api/mall/address")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
public class MallAddressController {

    private final MemberAddressService memberAddressService;

    @GetMapping("/list")
    public Result<List<MemberAddress>> list() {
        return Result.ok(memberAddressService.list(SecurityUtils.getMemberId()));
    }

    @GetMapping("/{id}")
    public Result<MemberAddress> detail(@PathVariable Long id) {
        return Result.ok(memberAddressService.get(id, SecurityUtils.getMemberId()));
    }

    @PostMapping
    public Result<Void> save(@Valid @RequestBody MemberAddress address) {
        memberAddressService.save(address, SecurityUtils.getMemberId());
        return Result.ok("地址已保存", null);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody MemberAddress address) {
        memberAddressService.update(id, address, SecurityUtils.getMemberId());
        return Result.ok("地址已更新", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        memberAddressService.delete(id, SecurityUtils.getMemberId());
        return Result.ok("地址已删除", null);
    }

    @PutMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable Long id) {
        memberAddressService.setDefault(id, SecurityUtils.getMemberId());
        return Result.ok("已设为默认地址", null);
    }
}
