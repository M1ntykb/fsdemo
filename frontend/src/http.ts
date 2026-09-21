import axios from "axios";

export const http = axios.create({
  baseURL: "/api",
});

http.interceptors.request.use((config) => {
  const token = sessionStorage.getItem("token");
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

http.interceptors.response.use(
  (res) => res,
  async (err: unknown) => {
    const response = axios.isAxiosError(err) ? err.response : undefined;
    const url = axios.isAxiosError(err) ? String(err.config?.url ?? "") : "";
    if (response?.status === 401 && !url.includes("/auth/login")) {
      sessionStorage.clear();
      if (!window.location.pathname.startsWith("/login")) {
        window.location.href = "/login";
      }
    }
    const data = response?.data;
    if (data instanceof Blob) {
      try {
        const parsed = JSON.parse(await data.text()) as { message?: string };
        return Promise.reject(new Error(parsed.message || "请求失败"));
      } catch {
        return Promise.reject(new Error("请求失败"));
      }
    }
    if (data && typeof data === "object" && "message" in data && typeof data.message === "string") {
      return Promise.reject(new Error(data.message));
    }
    return Promise.reject(err instanceof Error ? err : new Error("请求失败"));
  },
);
