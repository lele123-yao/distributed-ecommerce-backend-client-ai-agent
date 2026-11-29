package com.mall.module.brand.controller;

import com.mall.common.PageResult;
import com.mall.common.Result;
import com.mall.module.brand.entity.Brand;
import com.mall.module.brand.service.BrandService;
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
 * 品牌管理
 */
@RestController
@RequestMapping("/api/brands")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class BrandController {

    private final BrandService brandService;

    @GetMapping("/list")
    public Result<List<Brand>> listAll() {
        return Result.ok(brandService.listAll());
    }

    @GetMapping("/page")
    public Result<PageResult<Brand>> page(@RequestParam(defaultValue = "1") long pageNum,
                                           @RequestParam(defaultValue = "10") long pageSize,
                                           @RequestParam(required = false) String name,
                                           @RequestParam(required = false) Integer status) {
        return Result.ok(brandService.page(pageNum, pageSize, name, status));
    }

    @PostMapping
    public Result<Void> save(@Valid @RequestBody Brand brand) {
        brandService.save(brand);
        return Result.ok("新增成功", null);
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody Brand brand) {
        brand.setId(id);
        brandService.update(brand);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        brandService.delete(id);
        return Result.ok("删除成功", null);
    }
}
