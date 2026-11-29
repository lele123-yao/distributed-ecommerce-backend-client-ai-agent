package com.mall.module.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mall.common.PageResult;
import com.mall.common.exception.BusinessException;
import com.mall.module.brand.entity.Brand;
import com.mall.module.brand.service.BrandService;
import com.mall.module.category.entity.ProductCategory;
import com.mall.module.category.service.CategoryService;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品业务
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductMapper productMapper;
    private final CategoryService categoryService;
    private final BrandService brandService;

    public PageResult<Product> page(long pageNum, long pageSize, String name, Long categoryId,
                                    Long brandId, Integer status) {
        Page<Product> page = productMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Product>()
                        .like(StringUtils.hasText(name), Product::getName, name)
                        .eq(categoryId != null, Product::getCategoryId, categoryId)
                        .eq(brandId != null, Product::getBrandId, brandId)
                        .eq(status != null, Product::getStatus, status)
                        .orderByDesc(Product::getId));
        fillNames(page.getRecords());
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    public Product detail(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        fillNames(List.of(product));
        return product;
    }

    public void save(Product product) {
        if (categoryService.loadTree().stream().noneMatch(c -> containsId(c, product.getCategoryId()))) {
            throw new BusinessException("商品分类不存在");
        }
        if (product.getSales() == null) {
            product.setSales(0);
        }
        if (product.getStatus() == null) {
            product.setStatus(1);
        }
        productMapper.insert(product);
    }

    public void update(Product product) {
        if (product.getId() == null) {
            throw new BusinessException("商品ID不能为空");
        }
        Product exist = productMapper.selectById(product.getId());
        if (exist == null) {
            throw new BusinessException("商品不存在");
        }
        productMapper.updateById(product);
    }

    public void changeStatus(Long id, Integer status) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        Product update = new Product();
        update.setId(id);
        update.setStatus(status);
        productMapper.updateById(update);
    }

    public void delete(Long id) {
        productMapper.deleteById(id);
    }

    /**
     * 回填分类名称、品牌名称，避免前端二次请求
     */
    private void fillNames(List<Product> products) {
        if (products.isEmpty()) {
            return;
        }
        Map<Long, String> categoryNames = new HashMap<>(32);
        categoryService.loadTree().forEach(c -> collectCategory(c, categoryNames));
        Map<Long, String> brandNames = new HashMap<>(32);
        List<Brand> brands = brandService.listAll();
        brands.forEach(b -> brandNames.put(b.getId(), b.getName()));
        for (Product p : products) {
            p.setCategoryName(categoryNames.get(p.getCategoryId()));
            p.setBrandName(brandNames.get(p.getBrandId()));
        }
    }

    private void collectCategory(ProductCategory category, Map<Long, String> target) {
        target.put(category.getId(), category.getName());
        if (category.getChildren() != null) {
            category.getChildren().forEach(child -> collectCategory(child, target));
        }
    }

    private boolean containsId(ProductCategory category, Long id) {
        if (id == null) {
            return false;
        }
        if (id.equals(category.getId())) {
            return true;
        }
        if (category.getChildren() != null) {
            return category.getChildren().stream().anyMatch(c -> containsId(c, id));
        }
        return false;
    }
}
