package com.mall.module.member.controller;

import com.mall.common.PageResult;
import com.mall.common.Result;
import com.mall.module.member.entity.Member;
import com.mall.module.member.service.MemberService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 会员管理
 */
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class MemberController {

    private final MemberService memberService;

    @GetMapping("/page")
    public Result<PageResult<Member>> page(@RequestParam(defaultValue = "1") long pageNum,
                                           @RequestParam(defaultValue = "10") long pageSize,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) Integer level,
                                           @RequestParam(required = false) Integer status) {
        return Result.ok(memberService.page(pageNum, pageSize, keyword, level, status));
    }

    @GetMapping("/options")
    public Result<List<Member>> options() {
        return Result.ok(memberService.options());
    }

    @PostMapping
    public Result<Void> save(@Valid @RequestBody Member member) {
        memberService.save(member);
        return Result.ok("新增成功", null);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody Member member) {
        member.setId(id);
        memberService.update(member);
        return Result.ok("修改成功", null);
    }

    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        memberService.changeStatus(id, status);
        return Result.ok("状态已更新", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        memberService.delete(id);
        return Result.ok("删除成功", null);
    }
}
