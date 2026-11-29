package com.mall.module.member.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.mall.common.exception.BusinessException;
import com.mall.module.member.entity.MemberAddress;
import com.mall.module.member.mapper.MemberAddressMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 会员收货地址业务：所有操作均以当前登录会员为数据边界
 */
@Service
@RequiredArgsConstructor
public class MemberAddressService {

    private final MemberAddressMapper memberAddressMapper;

    public List<MemberAddress> list(Long userId) {
        return memberAddressMapper.selectList(new LambdaQueryWrapper<MemberAddress>()
                .eq(MemberAddress::getUserId, userId)
                .orderByDesc(MemberAddress::getIsDefault)
                .orderByDesc(MemberAddress::getId));
    }

    public MemberAddress get(Long id, Long userId) {
        MemberAddress address = memberAddressMapper.selectById(id);
        if (address == null || !userId.equals(address.getUserId())) {
            throw new BusinessException("收货地址不存在");
        }
        return address;
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(MemberAddress address, Long userId) {
        address.setId(null);
        address.setUserId(userId);
        address.setIsDefault(address.getIsDefault() == null ? 0 : address.getIsDefault());
        // 首个地址自动设为默认
        Long count = memberAddressMapper.selectCount(new LambdaQueryWrapper<MemberAddress>()
                .eq(MemberAddress::getUserId, userId));
        if (count == 0) {
            address.setIsDefault(1);
        }
        if (address.getIsDefault() == 1) {
            clearDefault(userId);
        }
        memberAddressMapper.insert(address);
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, MemberAddress address, Long userId) {
        get(id, userId);
        address.setId(id);
        address.setUserId(userId);
        if (address.getIsDefault() != null && address.getIsDefault() == 1) {
            clearDefault(userId);
        }
        memberAddressMapper.updateById(address);
    }

    public void delete(Long id, Long userId) {
        get(id, userId);
        memberAddressMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long id, Long userId) {
        get(id, userId);
        clearDefault(userId);
        MemberAddress update = new MemberAddress();
        update.setId(id);
        update.setIsDefault(1);
        memberAddressMapper.updateById(update);
    }

    private void clearDefault(Long userId) {
        memberAddressMapper.update(null, new LambdaUpdateWrapper<MemberAddress>()
                .set(MemberAddress::getIsDefault, 0)
                .eq(MemberAddress::getUserId, userId));
    }
}
