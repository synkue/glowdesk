import axios from 'axios'
import { ElMessage } from 'element-plus'

const service = axios.create({ baseURL: '/api', timeout: 30000 })

export const tokenStore = {
  get access() { return localStorage.getItem('gd_access') || '' },
  set access(v: string) { if (v) localStorage.setItem('gd_access', v); else localStorage.removeItem('gd_access') },
  get refresh() { return localStorage.getItem('gd_refresh') || '' },
  set refresh(v: string) { if (v) localStorage.setItem('gd_refresh', v); else localStorage.removeItem('gd_refresh') },
  get store() { return localStorage.getItem('gd_store') || '' },
  set store(v: string) { if (v) localStorage.setItem('gd_store', v); else localStorage.removeItem('gd_store') },
}

let refreshing: Promise<boolean> | null = null

async function doRefresh(): Promise<boolean> {
  const rt = tokenStore.refresh
  if (!rt) return false
  try {
    const res = await axios.post('/api/auth/refresh', { refreshToken: rt })
    const d = res.data?.data
    if (res.data?.code === 0 && d?.accessToken) {
      tokenStore.access = d.accessToken
      if (d.refreshToken) tokenStore.refresh = d.refreshToken
      return true
    }
  } catch {
    // ignore
  }
  return false
}

function toLogin() {
  tokenStore.access = ''
  tokenStore.refresh = ''
  tokenStore.store = ''
  if (!location.pathname.startsWith('/login')) {
    location.href = '/login'
  }
}

service.interceptors.request.use((config) => {
  const token = tokenStore.access
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = 'Bearer ' + token
  }
  const store = tokenStore.store
  if (store && !config.headers?.['X-No-Store']) {
    config.headers = config.headers || {}
    config.headers['X-Store-Id'] = store
  }
  return config
})

service.interceptors.response.use(
  async (res) => {
    const body = res.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) return body.data
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  async (error) => {
    const { response, config } = error
    const status = response?.status
    const url: string = config?.url || ''
    if (status === 401 && !url.includes('/auth/login') && !url.includes('/auth/refresh') && !config?._retry) {
      config._retry = true
      if (!refreshing) {
        refreshing = doRefresh().finally(() => { refreshing = null })
      }
      const ok = await refreshing
      if (ok) {
        return service(config)
      }
      toLogin()
      return Promise.reject(error)
    }
    const msg = response?.data?.message || (status === 403 ? '没有操作权限' : status === 404 ? '资源不存在' : '网络异常，请稍后重试')
    if (status !== 401) ElMessage.error(msg)
    return Promise.reject(error)
  },
)

export const http = {
  get<T = any>(url: string, params?: any, config?: any): Promise<T> {
    return service.get(url, { params, ...config }) as any
  },
  post<T = any>(url: string, data?: any, config?: any): Promise<T> {
    return service.post(url, data, config) as any
  },
  put<T = any>(url: string, data?: any, config?: any): Promise<T> {
    return service.put(url, data, config) as any
  },
  delete<T = any>(url: string, params?: any, config?: any): Promise<T> {
    return service.delete(url, { params, ...config }) as any
  },
  upload<T = any>(url: string, file: File): Promise<T> {
    const form = new FormData()
    form.append('file', file)
    return service.post(url, form, { headers: { 'Content-Type': 'multipart/form-data' } }) as any
  },
}

export default service
