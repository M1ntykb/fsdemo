/** Button-level permission helper (P4-D). Reads LoginUser from sessionStorage. */

export const SUPER_PERMISSION = '*'
/** Accepted alias for RuoYi-style super perm (also treated as super). */
export const SUPER_PERMISSION_ALIAS = '*:*:*'

export type LoginUserLike = {
  fullAccess?: boolean
  permissions?: string[]
}

export function readSessionUser(): LoginUserLike | null {
  try {
    const raw = sessionStorage.getItem('user')
    if (!raw) return null
    return JSON.parse(raw) as LoginUserLike
  } catch {
    return null
  }
}

export function normalizePermissions(user: LoginUserLike | null | undefined): string[] {
  if (!user) return []
  // Source of truth: login/getInfo permissions[]. Do NOT map fullAccess -> * (data-scope only).
  if (Array.isArray(user.permissions)) return user.permissions
  return []
}

/** Persist permissions onto user when API omitted them (login normalize). */
export function withNormalizedPermissions<T extends LoginUserLike>(user: T): T {
  if (Array.isArray(user.permissions)) return user
  return {
    ...user,
    permissions: [],
  }
}

function isSuper(perms: string[]): boolean {
  return perms.includes(SUPER_PERMISSION) || perms.includes(SUPER_PERMISSION_ALIAS)
}

/**
 * Whether current session user holds any of the needed permission codes.
 * OR semantics (RuoYi v-hasPermi style).
 */
export function hasPermi(needed: string | string[]): boolean {
  const perms = normalizePermissions(readSessionUser())
  if (isSuper(perms)) return true
  const needList = Array.isArray(needed) ? needed : [needed]
  if (needList.length === 0) return false
  return needList.some((code) => perms.includes(code))
}

/**
 * Optional GET /api/auth/getInfo when backend exposes it.
 * 404 / network error → null (skip gracefully).
 */
export async function fetchGetInfo(): Promise<LoginUserLike | null> {
  try {
    const token = sessionStorage.getItem('token')
    if (!token) return null
    const res = await fetch('/api/auth/getInfo', {
      method: 'GET',
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: 'application/json',
      },
    })
    if (res.status === 404) return null
    if (!res.ok) return null
    const body = (await res.json()) as { data?: LoginUserLike } & LoginUserLike
    const data = (body?.data ?? body) as LoginUserLike
    if (!data || typeof data !== 'object') return null
    return withNormalizedPermissions(data)
  } catch {
    return null
  }
}
