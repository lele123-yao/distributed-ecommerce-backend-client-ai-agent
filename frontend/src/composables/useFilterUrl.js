/**
 * 筛选条件与地址栏（route.query）双向同步工具
 * 说明：这里导出的是纯函数，不依赖响应式上下文，页面里按需调用即可。
 * 目的：刷新页面、复制分享链接时仍能保留当前筛选条件，同时保持地址栏干净。
 */

/** 空值判断：空串 / null / undefined 都视为“未设置” */
const isEmpty = (value) => value === undefined || value === null || value === ''

/**
 * 从地址栏还原筛选条件
 * 把 route.query 中与 defaults 同名的键，按 defaults 的类型还原后返回，只返回非空项
 * @param {Object} routeQuery 路由 query 对象（route.query）
 * @param {Object} defaults 默认筛选对象，用于判断字段类型与默认值
 * @returns {Object} 可直接 Object.assign 到 query 上的筛选条件
 */
export function readFilterFromUrl(routeQuery, defaults = {}) {
  const result = {}
  if (!routeQuery || !defaults) return result
  Object.keys(defaults).forEach((key) => {
    // 地址栏出现重复参数时会得到数组，这里取第一个值
    const raw = Array.isArray(routeQuery[key]) ? routeQuery[key][0] : routeQuery[key]
    if (isEmpty(raw)) return
    const def = defaults[key]
    if (typeof def === 'number') {
      const num = Number(raw)
      if (!Number.isNaN(num)) result[key] = num
      return
    }
    if (typeof def === 'string') {
      result[key] = String(raw)
      return
    }
    // 默认值为 null 时无法从默认值推断类型：数字字符串还原成 number，便于 el-select 正确回显选中项
    if (typeof raw === 'string' && raw.trim() !== '' && !Number.isNaN(Number(raw))) {
      result[key] = Number(raw)
    } else {
      result[key] = raw
    }
  })
  return result
}

/**
 * 把当前筛选条件写回地址栏
 * 只写“非默认且非空”的字段（pageNum / pageSize 始终不写，保持地址栏干净），
 * 使用 router.replace，避免刷新筛选时污染浏览器历史栈
 * @param {import('vue-router').Router} router 路由实例
 * @param {Object} query 当前筛选条件
 * @param {Object} defaults 默认筛选对象
 */
export function writeFilterToUrl(router, query, defaults = {}) {
  if (!router || !query || !defaults) return
  const target = {}
  Object.keys(defaults).forEach((key) => {
    if (key === 'pageNum' || key === 'pageSize') return
    const value = query[key]
    if (isEmpty(value)) return
    // 与默认值相同则不写入，地址栏只保留真正生效的筛选条件
    if (value === defaults[key]) return
    target[key] = Array.isArray(value) ? value.join(',') : String(value)
  })
  const navigation = router.replace({ query: target })
  if (navigation && typeof navigation.catch === 'function') navigation.catch(() => {})
}
