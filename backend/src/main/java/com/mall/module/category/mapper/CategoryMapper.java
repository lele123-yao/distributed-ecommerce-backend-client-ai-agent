package com.mall.module.category.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mall.module.category.entity.ProductCategory;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CategoryMapper extends BaseMapper<ProductCategory> {
}
