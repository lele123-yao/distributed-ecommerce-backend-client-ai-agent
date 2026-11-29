package com.mall.module.seckill.controller;

import com.mall.common.Result;
import com.mall.module.member.entity.MemberAddress;
import com.mall.module.member.service.MemberAddressService;
import com.mall.module.order.entity.MallOrder;
import com.mall.module.seckill.dto.MallSeckillBuyDTO;
import com.mall.module.seckill.entity.SeckillActivity;
import com.mall.module.seckill.service.SeckillService;
import com.mall.security.NoLogin;
import com.mall.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * C 端秒杀专区：浏览免登录，抢购需会员登录
 */
@RestController
@RequestMapping("/api/mall/seckill")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
public class MallSeckillController {

    private final SeckillService seckillService;
    private final MemberAddressService memberAddressService;

    @NoLogin
    @PreAuthorize("permitAll()")
    @GetMapping("/available")
    public Result<List<SeckillActivity>> available() {
        return Result.ok(seckillService.listAvailable());
    }

    @PostMapping("/{id}/buy")
    public Result<MallOrder> buy(@PathVariable Long id, @Valid @RequestBody MallSeckillBuyDTO dto) {
        Long memberId = SecurityUtils.getMemberId();
        MemberAddress address = memberAddressService.get(dto.getAddressId(), memberId);
        return Result.ok("抢购成功", seckillService.buyForMember(id, memberId, dto.getQuantity(),
                address.getReceiver(), address.getPhone(), address.fullAddress()));
    }
}
