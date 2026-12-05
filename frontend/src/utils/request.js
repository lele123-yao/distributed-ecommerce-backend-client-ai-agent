import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'

// 统一的 Axios 实例：所有请求自动携带 JWT
const service = axios.create({
  baseURL: '/api',
  timeout: 15000
})

let redirecting = false

service.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('mall_token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

service.interceptors.response.use(
  (response) => {
    const body = response.data
    // 后端统一返回 Result：{ code, msg, data }
    if (body && typeof body.code !== 'undefined') {
      if (body.code === 200) {
        return body
      }
      if (body.code === 401) {
        handleUnauthorized(body.msg)
        return Promise.reject(new Error(body.msg || '登录已失效'))
      }
      ElMessage.error(body.msg || '操作失败')
      return Promise.reject(new Error(body.msg || '操作失败'))
    }
    return body
  },
  (error) => {
    const status = error?.response?.status
    if (status === 401) {
      handleUnauthorized('登录状态已失效，请重新登录')
    } else if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请稍后重试')
    } else {
      ElMessage.error(error?.response?.data?.msg || '网络异常，请检查后端服务是否启动')
    }
    return Promise.reject(error)
  }
)

function handleUnauthorized(msg) {
  if (redirecting) return
  redirecting = true
  localStorage.removeItem('mall_token')
  localStorage.removeItem('mall_user')
  ElMessageBox.alert(msg || '登录状态已失效，请重新登录', '提示', {
    confirmButtonText: '重新登录',
    type: 'warning',
    showClose: false
  })
    .then(() => {
      redirecting = false
      const current = window.location.hash.replace('#', '') || '/'
      if (current !== '/login') {
        const memberMode = current.startsWith('/mall') ? '&mode=member' : ''
        window.location.href = `/#/login?redirect=${encodeURIComponent(current)}${memberMode}`
      }
    })
    .catch(() => {
      redirecting = false
    })
}

export default service
