package com.mall.module.product.controller;

import com.mall.common.PageResult;
import com.mall.common.Result;
import com.mall.module.category.entity.ProductCategory;
import com.mall.module.category.service.CategoryService;
import com.mall.module.product.entity.Product;
import com.mall.module.product.service.ProductService;
import com.mall.security.NoLogin;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * C 端商品浏览：全部免登录，只返回上架商品
 */
@RestController
@RequestMapping("/api/mall/products")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
public class MallProductController {

    private final ProductService productService;
    private final CategoryService categoryService;

    @NoLogin
    @PreAuthorize("permitAll()")
    @GetMapping("/page")
    public Result<PageResult<Product>> page(@RequestParam(defaultValue = "1") long pageNum,
                                            @RequestParam(defaultValue = "12") long pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) Long categoryId) {
        return Result.ok(productService.page(pageNum, pageSize, keyword, categoryId, null, 1));
    }

    @NoLogin
    @PreAuthorize("permitAll()")
    @GetMapping("/{id}")
    public Result<Product> detail(@PathVariable Long id) {
        Product product = productService.detail(id);
        if (product.getStatus() == null || product.getStatus() != 1) {
            throw new com.mall.common.exception.BusinessException("商品已下架");
        }
        return Result.ok(product);
    }

    @NoLogin
    @PreAuthorize("permitAll()")
    @GetMapping("/categories")
    public Result<List<ProductCategory>> categories() {
        return Result.ok(filterEnabled(categoryService.tree()));
    }

    /**
     * 只保留启用的分类节点
     */
    private List<ProductCategory> filterEnabled(List<ProductCategory> source) {
        List<ProductCategory> result = new ArrayList<>();
        for (ProductCategory category : source) {
            if (category.getStatus() != null && category.getStatus() != 1) {
                continue;
            }
            List<ProductCategory> children = category.getChildren();
            category.setChildren(children == null ? new ArrayList<>() : filterEnabled(children));
            result.add(category);
        }
        return result;
    }
}
