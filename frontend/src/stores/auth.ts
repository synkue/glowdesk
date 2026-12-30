import { defineStore } from 'pinia'
import { http, tokenStore } from '@/api/http'

interface MenuNode {
  id: number
  parentId: number
  name: string
  path?: string
  component?: string
  icon?: string
  type?: string
  children?: MenuNode[]
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: tokenStore.access,
    user: null as any,
    permissions: [] as string[],
    menus: [] as MenuNode[],
    features: [] as string[],
    stores: [] as any[],
    defaultStoreId: null as number | null,
    currentStoreId: Number(tokenStore.store) || null as number | null,
    dataScope: '' as string,
    loaded: false,
  }),
  getters: {
    isPlatform: (state) => state.user?.userType === 'PLATFORM',
    displayName: (state) => state.user?.nickname || state.user?.username || '用户',
    tenantName: (state) => state.user?.tenantName || (state.user?.userType === 'PLATFORM' ? '平台运营中心' : ''),
  },
  actions: {
    applyAuth(data: any) {
      if (data.accessToken) {
        tokenStore.access = data.accessToken
        this.token = data.accessToken
      }
      if (data.refreshToken) {
        tokenStore.refresh = data.refreshToken
      }
      if (data.user !== undefined) this.user = data.user
      this.permissions = data.permissions || []
      this.menus = data.menus || []
      this.features = data.features || []
      if (data.stores !== undefined) this.stores = data.stores || []
      this.defaultStoreId = data.defaultStoreId ?? null
      this.dataScope = data.dataScope || ''
      const stored = Number(tokenStore.store)
      const valid = stored && this.stores.some((s) => s.id === stored)
      if (!valid) {
        const initial = this.defaultStoreId || (this.stores[0]?.id ?? null)
        this.currentStoreId = initial
        tokenStore.store = initial ? String(initial) : ''
      } else {
        this.currentStoreId = stored
      }
      this.loaded = true
    },
    async login(username: string, password: string) {
      const data = await http.post('/auth/login', { username, password })
      this.applyAuth(data)
      return data
    },
    async fetchMe() {
      const data = await http.get('/auth/me')
      this.applyAuth(data)
      return data
    },
    async switchStore(storeId: number) {
      this.currentStoreId = storeId
      tokenStore.store = String(storeId)
    },
    hasPerm(perm?: string | string[]) {
      if (!perm) return true
      if (this.isPlatform) return true
      const list = Array.isArray(perm) ? perm : [perm]
      return list.some((p) => this.permissions.includes(p))
    },
    async logout() {
      try {
        await http.post('/auth/logout', { refreshToken: tokenStore.refresh })
      } catch {
        // ignore
      }
      tokenStore.access = ''
      tokenStore.refresh = ''
      tokenStore.store = ''
      this.$reset()
      this.token = ''
    },
  },
})
