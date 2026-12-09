import { reactive } from 'vue'

const TOKEN_KEY = 'dineflow-token'
const USER_KEY = 'dineflow-user'

export interface AuthUser {
  userId: number
  role: string
  displayName: string
  mustChangePassword?: boolean
}

function readUser(): AuthUser | null {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

export const auth = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  user: readUser(),
})

export function setAuth(token: string, user: AuthUser) {
  auth.token = token
  auth.user = user
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearAuth() {
  auth.token = ''
  auth.user = null
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function isAdmin() {
  return auth.user?.role === 'OWNER' || auth.user?.role === 'DISPATCHER'
}
