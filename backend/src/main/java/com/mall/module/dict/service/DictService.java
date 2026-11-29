package com.mall.module.dict.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mall.cache.TwoLevelCacheService;
import com.mall.common.PageResult;
import com.mall.common.constant.CacheKeys;
import com.mall.common.exception.BusinessException;
import com.mall.module.dict.entity.DictItem;
import com.mall.module.dict.entity.DictType;
import com.mall.module.dict.mapper.DictItemMapper;
import com.mall.module.dict.mapper.DictTypeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 数据字典业务
 * 字典项是典型的高频只读数据，读取时走 Caffeine + Redis 两级缓存
 */
@Service
@RequiredArgsConstructor
public class DictService {

    private final DictTypeMapper dictTypeMapper;
    private final DictItemMapper dictItemMapper;
    private final TwoLevelCacheService cacheService;

    // ==================== 字典类型 ====================

    public PageResult<DictType> pageTypes(long pageNum, long pageSize, String keyword) {
        Page<DictType> page = dictTypeMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<DictType>()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(DictType::getTypeCode, keyword)
                                .or()
                                .like(DictType::getTypeName, keyword))
                        .orderByAsc(DictType::getId));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    public List<DictType> listTypes() {
        return dictTypeMapper.selectList(new LambdaQueryWrapper<DictType>()
                .eq(DictType::getStatus, 1)
                .orderByAsc(DictType::getId));
    }

    public void saveType(DictType type) {
        DictType exist = dictTypeMapper.selectOne(new LambdaQueryWrapper<DictType>()
                .eq(DictType::getTypeCode, type.getTypeCode()).last("limit 1"));
        if (exist != null) {
            throw new BusinessException("字典编码已存在");
        }
        if (type.getStatus() == null) {
            type.setStatus(1);
        }
        dictTypeMapper.insert(type);
    }

    public void updateType(DictType type) {
        DictType old = dictTypeMapper.selectById(type.getId());
        if (old == null) {
            throw new BusinessException("字典类型不存在");
        }
        dictTypeMapper.updateById(type);
        // 编码可能变更，旧编码与新编码缓存都需要清理
        cacheService.evict(CacheKeys.dictItems(old.getTypeCode()));
        cacheService.evict(CacheKeys.dictItems(type.getTypeCode()));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteType(Long id) {
        DictType type = dictTypeMapper.selectById(id);
        if (type == null) {
            throw new BusinessException("字典类型不存在");
        }
        dictTypeMapper.deleteById(id);
        dictItemMapper.delete(new LambdaQueryWrapper<DictItem>().eq(DictItem::getTypeCode, type.getTypeCode()));
        cacheService.evict(CacheKeys.dictItems(type.getTypeCode()));
    }

    // ==================== 字典项 ====================

    /**
     * 按字典编码获取字典项（两级缓存 + 空值占位防穿透）
     */
    public List<DictItem> listItems(String typeCode) {
        return cacheService.get(CacheKeys.dictItems(typeCode), new TypeReference<List<DictItem>>() {
        }, () -> dictItemMapper.selectList(new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getTypeCode, typeCode)
                .eq(DictItem::getStatus, 1)
                .orderByAsc(DictItem::getSort)
                .orderByAsc(DictItem::getId)));
    }

    public PageResult<DictItem> pageItems(long pageNum, long pageSize, String typeCode, String keyword) {
        Page<DictItem> page = dictItemMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<DictItem>()
                        .eq(StringUtils.hasText(typeCode), DictItem::getTypeCode, typeCode)
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(DictItem::getItemLabel, keyword)
                                .or()
                                .like(DictItem::getItemValue, keyword))
                        .orderByAsc(DictItem::getSort)
                        .orderByAsc(DictItem::getId));
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    public void saveItem(DictItem item) {
        DictType type = dictTypeMapper.selectOne(new LambdaQueryWrapper<DictType>()
                .eq(DictType::getTypeCode, item.getTypeCode()).last("limit 1"));
        if (type == null) {
            throw new BusinessException("字典类型不存在，请先创建字典类型");
        }
        if (item.getSort() == null) {
            item.setSort(0);
        }
        if (item.getStatus() == null) {
            item.setStatus(1);
        }
        dictItemMapper.insert(item);
        cacheService.evict(CacheKeys.dictItems(item.getTypeCode()));
    }

    public void updateItem(DictItem item) {
        DictItem old = dictItemMapper.selectById(item.getId());
        if (old == null) {
            throw new BusinessException("字典项不存在");
        }
        dictItemMapper.updateById(item);
        cacheService.evict(CacheKeys.dictItems(old.getTypeCode()));
        if (item.getTypeCode() != null) {
            cacheService.evict(CacheKeys.dictItems(item.getTypeCode()));
        }
    }

    public void deleteItem(Long id) {
        DictItem old = dictItemMapper.selectById(id);
        if (old == null) {
            return;
        }
        dictItemMapper.deleteById(id);
        cacheService.evict(CacheKeys.dictItems(old.getTypeCode()));
    }

    /**
     * 手动刷新字典缓存（演示两级缓存失效）
     */
    public void refreshCache(String typeCode) {
        cacheService.evict(CacheKeys.dictItems(typeCode));
    }
}
