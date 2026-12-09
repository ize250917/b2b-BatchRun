import axios, { type AxiosRequestConfig } from 'axios'
import { auth, clearAuth } from '@/auth'

interface ApiBody<T> {
  code: number
  message: string
  data: T
}

const http = axios.create({ timeout: 15000 })

http.interceptors.request.use((config) => {
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data as ApiBody<unknown>
    if (body && typeof body.code === 'number' && body.code !== 0) {
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body ? body.data : response.data
  },
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      clearAuth()
      if (location.pathname !== '/login') location.href = '/login'
    }
    const message = error.response?.data?.message || error.message || '请求失败'
    return Promise.reject(new Error(message))
  },
)

export function api<T>(config: AxiosRequestConfig): Promise<T> {
  return http.request(config) as unknown as Promise<T>
}
