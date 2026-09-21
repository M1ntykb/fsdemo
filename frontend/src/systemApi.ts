import { http } from "./http";

async function unwrap<T>(promise: Promise<{ data: { code: number; message: string; data: T } }>): Promise<T> {
  const { data } = await promise;
  if (data.code !== 0) {
    throw new Error(data.message);
  }
  return data.data;
}

export interface SysDept {
  deptId?: number;
  parentId?: number;
  deptName: string;
  deptCategory?: string;
  orderNum?: number;
  phone?: string;
  email?: string;
  status?: string;
  region?: string;
  branch?: string;
  fillable?: number;
  children?: SysDept[];
}

export interface SysRole {
  roleId?: number;
  roleName: string;
  roleKey: string;
  roleSort?: number;
  dataScope?: string;
  status?: string;
  remark?: string;
}

export interface SysUserRow {
  userId: number;
  deptId: number;
  deptName?: string;
  userName: string;
  nickName: string;
  status: string;
  loginIp?: string;
  loginDate?: string;
  remark?: string;
  roleId?: number;
  roleName?: string;
  roleKey?: string;
}

export interface OnlineUser {
  token: string;
  username: string;
  displayName: string;
  roleCode: string;
  deptName?: string;
  loginIp?: string;
  loginTime?: string;
}

export function listDept(params?: { deptName?: string; status?: string }) {
  return unwrap<SysDept[]>(http.get("/system/dept/list", { params }));
}

export function treeDept() {
  return unwrap<SysDept[]>(http.get("/system/dept/treeselect"));
}

export function addDept(body: SysDept) {
  return unwrap<null>(http.post("/system/dept", body));
}

export function updateDept(body: SysDept) {
  return unwrap<null>(http.put("/system/dept", body));
}

export function removeDept(deptId: number) {
  return unwrap<null>(http.delete(`/system/dept/${deptId}`));
}

export function listUser(params?: { userName?: string; nickName?: string; deptId?: number; status?: string }) {
  return unwrap<{ rows: SysUserRow[]; total: number }>(http.get("/system/user/list", { params }));
}

export function getUser(userId: number) {
  return unwrap<{ user?: SysUserRow; roles: SysRole[] }>(http.get(`/system/user/${userId}`));
}

export function addUser(body: Record<string, unknown>) {
  return unwrap<null>(http.post("/system/user", body));
}

export function updateUser(body: Record<string, unknown>) {
  return unwrap<null>(http.put("/system/user", body));
}

export function removeUser(userId: number) {
  return unwrap<null>(http.delete(`/system/user/${userId}`));
}

export function resetUserPwd(userId: number, password: string) {
  return unwrap<null>(http.put("/system/user/resetPwd", { userId, password }));
}

export function listRole(params?: { roleName?: string; roleKey?: string; status?: string }) {
  return unwrap<{ rows: SysRole[]; total: number }>(http.get("/system/role/list", { params }));
}

export function addRole(body: SysRole) {
  return unwrap<null>(http.post("/system/role", body));
}

export function updateRole(body: SysRole) {
  return unwrap<null>(http.put("/system/role", body));
}

export function removeRole(roleId: number) {
  return unwrap<null>(http.delete(`/system/role/${roleId}`));
}

export function listOnline(params?: { ipaddr?: string; userName?: string }) {
  return unwrap<{ rows: OnlineUser[]; total: number }>(http.get("/monitor/online/list", { params }));
}

export function forceLogout(tokenId: string) {
  return unwrap<null>(http.delete(`/monitor/online/${tokenId}`));
}
