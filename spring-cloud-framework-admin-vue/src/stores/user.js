import { defineStore } from 'pinia'
import { ref } from 'vue'
import http from '@/utils/http'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const refreshToken = ref(localStorage.getItem('refreshToken') || '')
  const userInfo = ref(JSON.parse(localStorage.getItem('userInfo') || 'null'))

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

  return { token, refreshToken, userInfo, login, logout, fetchUserInfo }
})
