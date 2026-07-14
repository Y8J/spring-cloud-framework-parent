import { defineStore } from 'pinia'
import { ref } from 'vue'
import axios from 'axios'
import http from '@/utils/http'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const refreshToken = ref(localStorage.getItem('refreshToken') || '')
  const userInfo = ref(JSON.parse(localStorage.getItem('userInfo') || 'null'))

  /** 防止并发刷新：多个请求同时 401 时复用同一个刷新 Promise */
  let refreshPromise = null

  /** 获取当前用户信息 */
  async function fetchUserInfo() {
    const res = await http.get('/user/info')
    userInfo.value = res.data
    localStorage.setItem('userInfo', JSON.stringify(res.data))
    return res.data
  }

  /** 登录 */
  async function login(username, password) {
    const res = await http.post('/auth/login', { username, password })
    const data = res.data
    token.value = data.accessToken
    refreshToken.value = data.refreshToken
    localStorage.setItem('token', data.accessToken)
    localStorage.setItem('refreshToken', data.refreshToken)
    // 登录成功后拉取用户信息（含角色和权限标识）
    await fetchUserInfo()
    return data
  }

  /**
   * 刷新 Access Token（自动防并发）。
   *
   * @return {Promise<string>} 新的 accessToken
   * @throws 刷新失败时抛出异常
   */
  async function refreshAccessToken() {
    // 正在刷新中，复用已有 Promise，防止并发刷新
    if (refreshPromise) {
      return refreshPromise
    }

    const currentRefreshToken = refreshToken.value
    if (!currentRefreshToken) {
      return Promise.reject(new Error('无可用 Refresh Token'))
    }

    refreshPromise = axios
      .post('/api/auth/refresh', { refreshToken: currentRefreshToken })
      .then((res) => {
        const data = res.data.data
        token.value = data.accessToken
        refreshToken.value = data.refreshToken
        localStorage.setItem('token', data.accessToken)
        localStorage.setItem('refreshToken', data.refreshToken)
        return data.accessToken
      })
      .finally(() => {
        refreshPromise = null
      })

    return refreshPromise
  }

  /** 退出登录 */
  async function logout() {
    try {
      await http.post('/auth/logout', { accessToken: token.value })
    } catch (e) {
      // ignore
    } finally {
      token.value = ''
      refreshToken.value = ''
      userInfo.value = null
      localStorage.removeItem('token')
      localStorage.removeItem('refreshToken')
      localStorage.removeItem('userInfo')
    }
  }

  return { token, refreshToken, userInfo, login, logout, fetchUserInfo, refreshAccessToken }
})
