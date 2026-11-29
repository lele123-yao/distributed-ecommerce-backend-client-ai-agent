package com.mall.module.brand.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mall.cache.TwoLevelCacheService;
import com.mall.common.PageResult;
import com.mall.common.constant.CacheKeys;
import com.mall.common.exception.BusinessException;
import com.mall.module.brand.entity.Brand;
import com.mall.module.brand.mapper.BrandMapper;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 品牌业务
 */
@Service
@RequiredArgsConstructor
public class BrandService {

    private final BrandMapper brandMapper;
    private final ProductMapper productMapper;
    private final TwoLevelCacheService cacheService;

    /**
     * 下拉框使用的全量品牌（走两级缓存）
     */
    public List<Brand> listAll() {
        return cacheService.get(CacheKeys.BRAND_LIST, new TypeReference<List<Brand>>() {
        }, () -> brandMapper.selectList(new LambdaQueryWrapper<Brand>()
                .orderByAsc(Brand::getSort)
                .orderByAsc(Brand::getId)));
    }

    public PageResult<Brand> page(long pageNum, long pageSize, String name, Integer status) {
        Page<Brand> page = brandMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Brand>()
                        .like(StringUtils.hasText(name), Brand::getName, name)
                        .eq(status != null, Brand::getStatus, status)
                        .orderByAsc(Brand::getSort)
                        .orderByDesc(Brand::getId));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    public void save(Brand brand) {
        validateNameUnique(brand.getName(), null);
        if (brand.getSort() == null) {
            brand.setSort(0);
        }
        if (brand.getStatus() == null) {
            brand.setStatus(1);
        }
        brandMapper.insert(brand);
        cacheService.evict(CacheKeys.BRAND_LIST);
    }

    public void update(Brand brand) {
        if (brand.getId() == null) {
            throw new BusinessException("品牌ID不能为空");
        }
        validateNameUnique(brand.getName(), brand.getId());
        brandMapper.updateById(brand);
        cacheService.evict(CacheKeys.BRAND_LIST);
    }

    public void delete(Long id) {
        long count = productMapper.selectCount(new LambdaQueryWrapper<Product>().eq(Product::getBrandId, id));
        if (count > 0) {
            throw new BusinessException("该品牌下还有 " + count + " 个商品，无法删除");
        }
        brandMapper.deleteById(id);
        cacheService.evict(CacheKeys.BRAND_LIST);
    }

    private void validateNameUnique(String name, Long excludeId) {
        if (!StringUtils.hasText(name)) {
            return;
        }
        Brand exist = brandMapper.selectOne(new LambdaQueryWrapper<Brand>()
                .eq(Brand::getName, name)
                .ne(excludeId != null, Brand::getId, excludeId)
                .last("limit 1"));
        if (exist != null) {
            throw new BusinessException("品牌名称已存在");
        }
    }
}
