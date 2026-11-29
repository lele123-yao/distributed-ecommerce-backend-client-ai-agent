package com.mall.module.member.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mall.common.PageResult;
import com.mall.common.exception.BusinessException;
import com.mall.module.member.entity.Member;
import com.mall.module.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会员业务
 */
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberMapper memberMapper;

    public PageResult<Member> page(long pageNum, long pageSize, String keyword, Integer level, Integer status) {
        Page<Member> page = memberMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Member>()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(Member::getUsername, keyword)
                                .or()
                                .like(Member::getNickname, keyword)
                                .or()
                                .like(Member::getPhone, keyword))
                        .eq(level != null, Member::getLevel, level)
                        .eq(status != null, Member::getStatus, status)
                        .orderByDesc(Member::getId));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    public List<Member> options() {
        return memberMapper.selectList(new LambdaQueryWrapper<Member>()
                .eq(Member::getStatus, 1)
                .orderByAsc(Member::getId)
                .last("limit 50"));
    }

    public void save(Member member) {
        Member exist = memberMapper.selectOne(new LambdaQueryWrapper<Member>()
                .eq(Member::getUsername, member.getUsername()).last("limit 1"));
        if (exist != null) {
            throw new BusinessException("会员账号已存在");
        }
        if (member.getLevel() == null) {
            member.setLevel(1);
        }
        if (member.getPoints() == null) {
            member.setPoints(0);
        }
        if (member.getStatus() == null) {
            member.setStatus(1);
        }
        member.setRegisterTime(LocalDateTime.now());
        memberMapper.insert(member);
    }

    public void update(Member member) {
        if (member.getId() == null) {
            throw new BusinessException("会员ID不能为空");
        }
        memberMapper.updateById(member);
    }

    public void changeStatus(Long id, Integer status) {
        Member update = new Member();
        update.setId(id);
        update.setStatus(status);
        memberMapper.updateById(update);
    }

    public void delete(Long id) {
        memberMapper.deleteById(id);
    }
}
