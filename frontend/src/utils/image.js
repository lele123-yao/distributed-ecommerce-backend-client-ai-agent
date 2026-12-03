/**
 * 图片展示工具
 * 商品 / 活动封面在数据库里存的是 text_to_image 接口 URL，image_size 多为 square。
 * 为了让卡片展示横屏大图，在渲染层把 image_size 替换成目标比例，不改数据库。
 */

/** 支持的横图比例（与 text_to_image 接口约定一致） */
export const LANDSCAPE_SIZES = {
  wide: 'landscape_16_9',
  normal: 'landscape_4_3'
}

/**
 * 把图片 URL 里的 image_size 参数替换为指定比例
 * @param {string} url 原始图片地址
 * @param {string} size 目标尺寸，默认 16:9 横图
 * @returns {string} 替换后的地址；非接口地址原样返回
 */
export const toLandscape = (url, size = LANDSCAPE_SIZES.wide) => {
  if (!url || typeof url !== 'string') return url
  if (!url.includes('text_to_image')) return url
  return url.replace(/image_size=[^&]+/, `image_size=${size}`)
}

/** 4:3 横图（窄一点的卡片用） */
export const toLandscape43 = (url) => toLandscape(url, LANDSCAPE_SIZES.normal)
