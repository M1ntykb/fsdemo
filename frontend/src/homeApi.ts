import { http } from "./http";

export interface HomeCardItem {
  orgId: number;
  orgName: string;
  status: string;
  year?: number;
  month?: number;
  node?: string;
  nodeLabel?: string;
  comment?: string | null;
}

export interface HomeCard {
  code: string;
  title: string;
  detail: string;
  status?: string;
  returned?: boolean;
  orgId?: number;
  orgName?: string;
  items: HomeCardItem[];
}

export interface OperLogItem {
  id: number;
  username: string;
  action: string;
  summary?: string;
  createdAt?: string;
}

export interface HomeViewData {
  year: number;
  month: number;
  cards: HomeCard[];
  logs: OperLogItem[];
}

export async function fetchHome(year: number, month: number): Promise<HomeViewData> {
  const { data } = await http.get<{ code: number; message?: string; data: HomeViewData }>("/home/cards", {
    params: { year, month },
  });
  if (data.code !== 0) {
    throw new Error(data.message || "加载失败");
  }
  return data.data;
}
