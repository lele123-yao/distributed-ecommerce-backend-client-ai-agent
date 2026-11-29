import dayjs from 'dayjs'

export const formatDateTime = (value) => {
  if (!value) return '-'
  return dayjs(value).format('YYYY-MM-DD HH:mm:ss')
}

export const formatDate = (value) => {
  if (!value) return '-'
  return dayjs(value).format('YYYY-MM-DD')
}

export const formatMoney = (value) => {
  if (value === null || value === undefined || value === '') return '0.00'
  return Number(value).toFixed(2)
}

// 订单状态字典
export const ORDER_STATUS = {
  0: { label: '待支付', type: 'warning' },
  1: { label: '已支付', type: 'success' },
  2: { label: '已关闭', type: 'info' },
  3: { label: '已完成', type: 'primary' },
  4: { label: '已发货', type: 'warning' }
}

// 上下架状态
export const SHELF_STATUS = {
  0: { label: '待上架', type: 'info' },
  1: { label: '已上架', type: 'success' },
  2: { label: '已下架', type: 'danger' }
}

// 会员等级
export const MEMBER_LEVEL = {
  1: { label: '普通会员', type: 'info' },
  2: { label: '白银会员', type: '' },
  3: { label: '黄金会员', type: 'warning' },
  4: { label: '铂金会员', type: 'danger' }
}
