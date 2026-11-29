import request from '@/utils/request'

// ============ 鉴权 ============
export const getPublicKey = () => request.get('/auth/public-key')
export const login = (data) => request.post('/auth/login', data)
export const logout = () => request.post('/auth/logout')
export const getUserInfo = () => request.get('/auth/info')
export const updateProfile = (params) => request.put('/auth/profile', null, { params })

// ============ 文件上传 ============
export const uploadFile = (file, dir = 'common') => {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('dir', dir)
  return request.post('/files/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

// ============ 商品分类 ============
export const getCategoryTree = () => request.get('/categories/tree')
export const saveCategory = (data) => request.post('/categories', data)
export const updateCategory = (id, data) => request.put(`/categories/${id}`, data)
export const deleteCategory = (id) => request.delete(`/categories/${id}`)

// ============ 品牌 ============
export const getBrandList = () => request.get('/brands/list')
export const getBrandPage = (params) => request.get('/brands/page', { params })
export const saveBrand = (data) => request.post('/brands', data)
export const updateBrand = (id, data) => request.put(`/brands/${id}`, data)
export const deleteBrand = (id) => request.delete(`/brands/${id}`)

// ============ 商品 ============
export const getProductPage = (params) => request.get('/products/page', { params })
export const getProductDetail = (id) => request.get(`/products/${id}`)
export const saveProduct = (data) => request.post('/products', data)
export const updateProduct = (id, data) => request.put(`/products/${id}`, data)
export const changeProductStatus = (id, status) =>
  request.put(`/products/${id}/status`, null, { params: { status } })
export const deleteProduct = (id) => request.delete(`/products/${id}`)

// ============ 数据字典 ============
export const getDictTypePage = (params) => request.get('/dict/types/page', { params })
export const getDictTypeList = () => request.get('/dict/types/list')
export const saveDictType = (data) => request.post('/dict/types', data)
export const updateDictType = (id, data) => request.put(`/dict/types/${id}`, data)
export const deleteDictType = (id) => request.delete(`/dict/types/${id}`)
export const getDictItems = (typeCode) => request.get('/dict/items', { params: { typeCode } })
export const getDictItemPage = (params) => request.get('/dict/items/page', { params })
export const saveDictItem = (data) => request.post('/dict/items', data)
export const updateDictItem = (id, data) => request.put(`/dict/items/${id}`, data)
export const deleteDictItem = (id) => request.delete(`/dict/items/${id}`)
export const refreshDictCache = (typeCode) =>
  request.post('/dict/items/cache/refresh', null, { params: { typeCode } })

// ============ 优惠券 ============
export const getCouponPage = (params) => request.get('/coupons/page', { params })
export const getAvailableCoupons = () => request.get('/coupons/available')
export const saveCoupon = (data) => request.post('/coupons', data)
export const updateCoupon = (id, data) => request.put(`/coupons/${id}`, data)
export const changeCouponStatus = (id, status) =>
  request.put(`/coupons/${id}/status`, null, { params: { status } })
export const deleteCoupon = (id) => request.delete(`/coupons/${id}`)
export const receiveCoupon = (id, memberId) =>
  request.post(`/coupons/${id}/receive`, null, { params: { memberId } })
export const getUserCouponPage = (params) => request.get('/coupons/user/page', { params })

// ============ 秒杀 ============
export const getSeckillPage = (params) => request.get('/seckill/page', { params })
export const getAvailableSeckill = () => request.get('/seckill/available')
export const saveSeckill = (data) => request.post('/seckill', data)
export const updateSeckill = (id, data) => request.put(`/seckill/${id}`, data)
export const changeSeckillStatus = (id, status) =>
  request.put(`/seckill/${id}/status`, null, { params: { status } })
export const deleteSeckill = (id) => request.delete(`/seckill/${id}`)
export const buySeckill = (id, data) => request.post(`/seckill/${id}/buy`, data)

// ============ 订单 ============
export const getOrderPage = (params) => request.get('/orders/page', { params })
export const getOrderDetail = (id) => request.get(`/orders/${id}`)
export const createOrder = (data) => request.post('/orders', data)
export const payOrder = (id) => request.put(`/orders/${id}/pay`)
export const closeOrder = (id) => request.put(`/orders/${id}/close`)
// 运营发货：填写物流单号
export const shipOrder = (id, trackingNo) =>
  request.put(`/orders/${id}/ship`, null, { params: { trackingNo } })

// ============ C 端会员认证 ============
export const memberLogin = (data) => request.post('/mall/auth/login', data)
export const memberRegister = (data) => request.post('/mall/auth/register', data)
export const memberLogout = () => request.post('/mall/auth/logout')
export const getMemberInfo = () => request.get('/mall/auth/info')
export const updateMemberProfile = (params) => request.put('/mall/auth/profile', null, { params })

// ============ C 端商品浏览 ============
export const getMallProductPage = (params) => request.get('/mall/products/page', { params })
export const getMallProductDetail = (id) => request.get(`/mall/products/${id}`)
export const getMallCategories = () => request.get('/mall/products/categories')

// ============ C 端优惠券 ============
export const getMallCoupons = () => request.get('/mall/coupons/available')
export const receiveMallCoupon = (id) => request.post(`/mall/coupons/${id}/receive`)
export const getMyCoupons = () => request.get('/mall/coupons/mine')
export const getUsableCoupons = (amount) =>
  request.get('/mall/coupons/usable', { params: { amount } })

// ============ C 端秒杀 ============
export const getMallSeckill = () => request.get('/mall/seckill/available')
export const buyMallSeckill = (id, data) => request.post(`/mall/seckill/${id}/buy`, data)

// ============ C 端购物车 ============
export const getCartList = () => request.get('/mall/cart/list')
export const addCart = (productId, quantity = 1) =>
  request.post('/mall/cart/add', null, { params: { productId, quantity } })
export const updateCartQuantity = (id, quantity) =>
  request.put(`/mall/cart/${id}`, null, { params: { quantity } })
export const removeCartItem = (id) => request.delete(`/mall/cart/${id}`)
export const clearCart = () => request.delete('/mall/cart/clear')

// ============ C 端收货地址 ============
export const getAddressList = () => request.get('/mall/address/list')
export const saveAddress = (data) => request.post('/mall/address', data)
export const updateAddress = (id, data) => request.put(`/mall/address/${id}`, data)
export const deleteAddress = (id) => request.delete(`/mall/address/${id}`)
export const setDefaultAddress = (id) => request.put(`/mall/address/${id}/default`)

// ============ C 端我的订单 ============
export const createMallOrder = (data) => request.post('/mall/orders', data)
export const getMyOrderPage = (params) => request.get('/mall/orders/page', { params })
export const getMyOrderDetail = (id) => request.get(`/mall/orders/${id}`)
export const payMyOrder = (id) => request.put(`/mall/orders/${id}/pay`)
export const confirmMyOrder = (id) => request.put(`/mall/orders/${id}/confirm`)
export const cancelMyOrder = (id) => request.put(`/mall/orders/${id}/cancel`)

// ============ 会员 ============
export const getMemberPage = (params) => request.get('/members/page', { params })
export const getMemberOptions = () => request.get('/members/options')
export const saveMember = (data) => request.post('/members', data)
export const updateMember = (id, data) => request.put(`/members/${id}`, data)
export const changeMemberStatus = (id, status) =>
  request.put(`/members/${id}/status`, null, { params: { status } })
export const deleteMember = (id) => request.delete(`/members/${id}`)

// ============ 仪表盘 ============
export const getDashboardAll = () => request.get('/dashboard/all')
