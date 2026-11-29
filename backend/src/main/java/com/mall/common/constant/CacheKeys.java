package com.mall.common.constant;

/**
 * 缓存 Key 统一管理
 * 约定：mall:cache:{业务}:{维度}
 */
public final class CacheKeys {

    public static final String PREFIX = "mall:cache:";

    /** 数据字典项列表 */
    public static final String DICT_ITEMS = PREFIX + "dict:items:";

    /** 商品分类树 */
    public static final String CATEGORY_TREE = PREFIX + "category:tree";

    /** 品牌列表 */
    public static final String BRAND_LIST = PREFIX + "brand:list";

    private CacheKeys() {
    }

    public static String dictItems(String typeCode) {
        return DICT_ITEMS + typeCode;
    }
}
