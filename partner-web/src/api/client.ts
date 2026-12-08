import axios from 'axios'
import { partnerDemoAdapter } from './demoMock'

const api = axios.create({
  baseURL: '/api/v1',
  timeout: 15000,
  adapter: import.meta.env.VITE_DEMO_MODE === 'true' ? partnerDemoAdapter : undefined
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('ejet_partner_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

api.interceptors.response.use(
  (res) => res.data,
  (err) => {
    const msg = err?.response?.data?.message || err.message || '请求失败'
    if (err?.response?.status === 401) {
      localStorage.removeItem('ejet_partner_token')
      localStorage.removeItem('ejet_partner_user')
    }
    return Promise.reject(new Error(msg))
  }
)

export default api

export const fmtMoney = (v: any, hidden = false) => {
  if (hidden) return '¥****.**'
  const n = Number(v ?? 0)
  return '¥' + n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
