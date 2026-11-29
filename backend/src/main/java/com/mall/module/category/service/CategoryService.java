package com.mall.module.category.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mall.cache.TwoLevelCacheService;
import com.mall.common.constant.CacheKeys;
import com.mall.common.exception.BusinessException;
import com.mall.module.category.entity.ProductCategory;
import com.mall.module.category.mapper.CategoryMapper;
import com.mall.module.product.entity.Product;
import com.mall.module.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品分类业务
 * 分类树是典型的高频只读数据，使用 Caffeine + Redis 两级缓存
 */
@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final TwoLevelCacheService cacheService;

    /**
     * 分类树（带两级缓存）
     */
    public List<ProductCategory> tree() {
        return cacheService.get(CacheKeys.CATEGORY_TREE,
                new TypeReference<List<ProductCategory>>() {
                },
                this::loadTree);
    }

    /**
     * 直接从数据库加载并组装树结构
     */
    public List<ProductCategory> loadTree() {
        List<ProductCategory> all = categoryMapper.selectList(new LambdaQueryWrapper<ProductCategory>()
                .orderByAsc(ProductCategory::getSort)
                .orderByAsc(ProductCategory::getId));
        return buildTree(all);
    }

    /**
     * 根据 parentId 组装多级树
     */
    public List<ProductCategory> buildTree(List<ProductCategory> all) {
        Map<Long, ProductCategory> idMap = new HashMap<>(all.size());
        all.forEach(c -> idMap.put(c.getId(), c));
        List<ProductCategory> roots = new ArrayList<>();
        for (ProductCategory c : all) {
            Long parentId = c.getParentId() == null ? 0L : c.getParentId();
            if (parentId == 0L) {
                roots.add(c);
            } else {
                ProductCategory parent = idMap.get(parentId);
                if (parent == null) {
                    roots.add(c);
                } else {
                    parent.getChildren().add(c);
                }
            }
        }
        return roots;
    }

    public void save(ProductCategory category) {
        if (category.getParentId() == null) {
            category.setParentId(0L);
        }
        if (category.getParentId() != 0L && categoryMapper.selectById(category.getParentId()) == null) {
            throw new BusinessException("上级分类不存在");
        }
        if (category.getSort() == null) {
            category.setSort(0);
        }
        if (category.getStatus() == null) {
            category.setStatus(1);
        }
        categoryMapper.insert(category);
        evictCache();
    }

    public void update(ProductCategory category) {
        if (category.getId() == null) {
            throw new BusinessException("分类ID不能为空");
        }
        if (category.getParentId() != null && category.getParentId().equals(category.getId())) {
            throw new BusinessException("上级分类不能选择自己");
        }
        categoryMapper.updateById(category);
        evictCache();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        long childCount = categoryMapper.selectCount(new LambdaQueryWrapper<ProductCategory>()
                .eq(ProductCategory::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException("请先删除下级分类");
        }
        long productCount = productMapper.selectCount(new LambdaQueryWrapper<Product>()
                .eq(Product::getCategoryId, id));
        if (productCount > 0) {
            throw new BusinessException("该分类下还有 " + productCount + " 个商品，无法删除");
        }
        categoryMapper.deleteById(id);
        evictCache();
    }

    private void evictCache() {
        cacheService.evict(CacheKeys.CATEGORY_TREE);
    }
}
