import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useUserStore } from '@/stores/user'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000
})

// 请求拦截器：自动携带 Token
http.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers.Authorization = `Bearer ${userStore.token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器：统一错误处理
http.interceptors.response.use(
  (response) => {
    const res = response.data
    // 兼容后端 Result 统一返回格式
    if (res.code !== undefined && res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (error) => {
    if (error.response) {
      const { status, config } = error.response
      if (status === 401) {
        const userStore = useUserStore()
        // 如果是刷新接口本身返回 401（refreshToken 也过期），直接踢到登录页
        if (config.url === '/auth/refresh') {
          userStore.logout()
          router.push({ name: 'Login', query: { redirect: router.currentRoute.value.fullPath } })
          ElMessage.error('登录已过期，请重新登录')
          return Promise.reject(error)
        }
        // 尝试用 refreshToken 自动续期，成功则重试原请求
        return userStore.refreshAccessToken().then((newToken) => {
          config.headers.Authorization = `Bearer ${newToken}`
          return http(config)
        }).catch(() => {
          userStore.logout()
          router.push({ name: 'Login', query: { redirect: router.currentRoute.value.fullPath } })
          ElMessage.error('登录已过期，请重新登录')
          return Promise.reject(error)
        })
      } else if (status === 403) {
        ElMessage.error('没有操作权限')
      } else {
        ElMessage.error(error.response.data?.message || `请求失败(${status})`)
      }
    } else {
      ElMessage.error('网络异常，请检查网络连接')
    }
    return Promise.reject(error)
  }
)

export default http
