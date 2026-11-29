import { defineStore } from 'pinia'
import {
  getPublicKey,
  login as loginApi,
  logout as logoutApi,
  getUserInfo,
  memberLogin,
  memberRegister,
  memberLogout,
  getMemberInfo
} from '@/api'
import { JSEncrypt } from 'jsencrypt'

// 兜底公钥：接口获取失败时使用（与后端 application.yml 中的 mall.rsa.public-key 一致）
const FALLBACK_PUBLIC_KEY =
  'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA2qmJD8YppSVOTvNAQZpCqcjs19QV9U2ODnQyeAps99lw1FZ7wlqNFigUCBl2laibXTwb3K41b0uuvnK1m2SJ+NCk/VEPrB513eZmrXAoQWohxCYsEMCLa0dp9iSnuC7JIjaaN5DtLyLIAw5NMq2fMnsIHqY2h4KY+1Kwht1hoeOhSMOqgvt9PhqKjPomEzBFQMbaWQc7LyCcvxvANWZ93+IeFjS4H7J0iw5ac5Ps5npO60ZYxgvA9xPOoxexKOj913NipVLUteEew7o2l5YXS8xelOu+WjY8ELsVDMMG8u3/AlNjTPPLrBKVVozUv3/B8KOugISIDqN/zvR45/jvBwIDAQAB'

/**
 * 用 RSA 公钥加密密码，避免明文密码在网络中传输
 */
export function encryptPassword(password, publicKey) {
  const key = (publicKey || FALLBACK_PUBLIC_KEY).replace(/-----[^-]+-----/g, '').replace(/\s/g, '')
  const encryptor = new JSEncrypt()
  encryptor.setPublicKey(
    '-----BEGIN PUBLIC KEY-----\n' + key + '\n-----END PUBLIC KEY-----'
  )
  const encrypted = encryptor.encrypt(password)
  if (!encrypted) {
    throw new Error('密码加密失败，请刷新页面重试')
  }
  return encrypted
}

/**
 * 获取后端 RSA 公钥，失败时使用内置公钥
 */
async function resolvePublicKey() {
  try {
    const res = await getPublicKey()
    if (res?.data?.publicKey) {
      return res.data.publicKey
    }
  } catch (e) {
    // 忽略，使用兜底公钥
  }
  return FALLBACK_PUBLIC_KEY
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('mall_token') || '',
    user: JSON.parse(localStorage.getItem('mall_user') || 'null')
  }),
  getters: {
    nickname: (state) => state.user?.nickname || state.user?.username || '会员',
    avatar: (state) => state.user?.avatar || '',
    userType: (state) => state.user?.userType || 'admin',
    isLogin: (state) => !!state.token,
    isMember: (state) => state.user?.userType === 'user'
  },
  actions: {
    /**
     * 运营后台登录
     */
    async login(form) {
      const publicKey = await resolvePublicKey()
      const encrypted = encryptPassword(form.password, publicKey)
      const res = await loginApi({ username: form.username, password: encrypted })
      this.saveLogin(res.data, 'admin')
      return res.data
    },
    /**
     * C 端会员登录
     */
    async loginMember(form) {
      const publicKey = await resolvePublicKey()
      const encrypted = encryptPassword(form.password, publicKey)
      const res = await memberLogin({ username: form.username, password: encrypted })
      this.saveLogin(res.data, 'user')
      return res.data
    },
    /**
     * C 端会员注册（注册成功即登录）
     */
    async registerMember(form) {
      const publicKey = await resolvePublicKey()
      const encrypted = encryptPassword(form.password, publicKey)
      const res = await memberRegister({ ...form, password: encrypted })
      this.saveLogin(res.data, 'user')
      return res.data
    },
    saveLogin(data, userType) {
      this.token = data.token
      this.user = {
        userId: data.userId,
        username: data.username,
        nickname: data.nickname,
        avatar: data.avatar,
        role: data.role,
        loginIp: data.loginIp,
        loginLocation: data.loginLocation,
        userType: data.userType || userType
      }
      localStorage.setItem('mall_token', this.token)
      localStorage.setItem('mall_user', JSON.stringify(this.user))
    },
    async loadUserInfo() {
      const res = this.isMember ? await getMemberInfo() : await getUserInfo()
      this.user = { ...this.user, ...res.data }
      localStorage.setItem('mall_user', JSON.stringify(this.user))
      return res.data
    },
    async logout() {
      try {
        if (this.isMember) {
          await memberLogout()
        } else {
          await logoutApi()
        }
      } catch (e) {
        // 即使后端登出失败也要清理本地状态
      }
      this.reset()
    },
    reset() {
      this.token = ''
      this.user = null
      localStorage.removeItem('mall_token')
      localStorage.removeItem('mall_user')
    }
  }
})
