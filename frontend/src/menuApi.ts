import { http } from "./http";

export interface RouteMeta {
  title?: string;
  icon?: string;
  link?: string;
  [key: string]: unknown;
}

export interface RouterVo {
  name?: string;
  path: string;
  component?: string;
  redirect?: string;
  hidden?: boolean;
  meta?: RouteMeta;
  children?: RouterVo[];
}

async function unwrap<T>(promise: Promise<{ data: { code: number; message: string; data: T } }>): Promise<T> {
  const { data } = await promise;
  if (data.code !== 0) {
    throw new Error(data.message || "请求失败");
  }
  return data.data;
}

/** GET /api/system/menu/getRouters — M/C tree only */
export function fetchRouters(): Promise<RouterVo[]> {
  return unwrap(http.get("/system/menu/getRouters"));
}
