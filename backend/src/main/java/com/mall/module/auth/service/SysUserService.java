package com.mall.module.auth.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mall.module.auth.entity.SysUser;
import com.mall.module.auth.mapper.SysUserMapper;
import org.springframework.stereotype.Service;

/**
 * 后台用户服务
 */
@Service
public class SysUserService extends ServiceImpl<SysUserMapper, SysUser> {
}
