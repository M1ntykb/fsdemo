import type { GridColumn } from "./sheetColumns";

function text(key: string, label: string, group: string, width = 120): GridColumn {
  return { key, label, group, width, editable: true, input: "text" };
}

function num(key: string, label: string, group: string, width = 110, formula = false): GridColumn {
  return { key, label, group, width, editable: !formula, formula, input: "number" };
}

export const ANNEX_SHEETS = [
  { code: "COST_FEE", label: "成本费用调整明细" },
  { code: "PROFIT_FEE", label: "利润费用调整明细" },
  { code: "RESEARCH", label: "科研费用分配" },
  { code: "SELFFUND", label: "自筹还原" },
  { code: "ASSET", label: "固定资产还原" },
  { code: "OFFBOOK", label: "账外应付" },
  { code: "AR", label: "应收账款明细" },
  { code: "PREPAY", label: "预付账款明细" },
] as const;

export type AnnexSheetCode = (typeof ANNEX_SHEETS)[number]["code"];

export function annexColumns(code: AnnexSheetCode): GridColumn[] {
  switch (code) {
    case "COST_FEE":
      return [
        text("c01", "序号", "成本费用", 70),
        text("c02", "项目", "成本费用", 280),
        {
          key: "c03",
          label: "方向",
          group: "成本费用",
          width: 90,
          editable: true,
          input: "select",
          options: ["调增", "调减"],
        },
        num("c04", "金额", "成本费用"),
        num("c05", "计入净额", "成本费用", 110, true),
        text("c06", "备注（说明）", "成本费用", 220),
      ];
    case "PROFIT_FEE":
      return [
        text("c01", "序号", "因素", 70),
        text("c02", "项目", "因素", 220),
        text("c03", "方向", "因素", 90),
        num("c04", "金额", "因素"),
        text("c05", "备注", "因素", 180),
        num("c06", "工资薪酬（防暑降温）", "项目调增", 160),
        num("c07", "社保统筹", "项目调增"),
        num("c08", "其他调增", "项目调增"),
        num("c09", "调增合计", "项目调增", 110, true),
        num("c10", "已入账工资", "项目调减"),
        num("c11", "设备折旧", "项目调减"),
        num("c12", "其他调减", "项目调减"),
        num("c13", "调减合计", "项目调减", 110, true),
      ];
    case "RESEARCH":
      return [
        text("c01", "序号", "科研", 70),
        text("c02", "单位名称", "科研", 140),
        text("c03", "项目名称", "科研", 180),
        num("c04", "预算金额", "科研"),
        num("c05", "总归集金额", "科研"),
        num("c06", "年度归集金额", "科研"),
        num("c07", "实际付款金额", "科研"),
        num("c08", "补贴金额", "科研"),
        num("c09", "考核调整", "科研", 110, true),
        text("c10", "备注", "科研", 140),
        text("c11", "依托项目", "科研", 160),
      ];
    case "SELFFUND":
      return [
        text("c01", "序号", "自筹", 70),
        text("c02", "单位名称", "自筹", 140),
        text("c03", "费用类别", "自筹", 160),
        num("c04", "金额", "自筹"),
        text("c06", "备注", "自筹", 160),
      ];
    case "ASSET":
      return [
        text("c01", "序号", "资产", 70),
        text("c02", "资产编号", "资产", 120),
        text("c03", "财务编号", "资产", 140),
        text("c04", "资产名称", "资产", 140),
        text("c05", "规格型号", "资产", 120),
        text("c06", "入账日期", "资产", 120),
        text("c07", "计量单位", "资产", 90),
        num("c08", "账面数量", "账面"),
        num("c09", "账面单价", "账面"),
        num("c10", "账面价值", "账面"),
        num("c11", "累计折旧", "账面"),
        num("c12", "账面净值", "账面", 110, true),
        text("c13", "盘点部门", "盘点", 120),
        num("c14", "盘点数量", "盘点"),
        text("c15", "盘点结果", "盘点", 100),
        text("c16", "设备状况", "盘点", 100),
        text("c17", "存放地点", "盘点", 120),
        text("c18", "管理人员", "盘点", 100),
        text("c19", "取得方式", "盘点", 100),
        text("c20", "是否账实相符", "盘点", 120),
        text("c21", "备注", "盘点", 140),
        text("c22", "资产分类", "折旧", 160),
        num("c23", "上期折旧", "折旧"),
        num("c26", "每期折旧额", "折旧"),
        num("c27", "本期折旧", "折旧"),
      ];
    case "OFFBOOK":
      return [
        text("c01", "序号", "账外应付", 70),
        text("c02", "项目名称", "账外应付", 200),
        text("c03", "分包商/供应商", "账外应付", 160),
        num("c04", "账外应付", "账外应付"),
        text("c05", "费用明细", "账外应付", 140),
        text("c06", "项目性质", "账外应付", 120),
        text("c07", "单位名称", "账外应付", 140),
        num("c08", "账内应付", "账外应付"),
      ];
    case "AR":
      return [
        text("c01", "项目代码", "项目", 110),
        text("c02", "费用主管部门", "项目", 140),
        text("c03", "项目代码2", "项目", 120),
        text("c04", "成本核算项目", "项目", 180),
        text("c05", "科目代码", "项目", 110),
        text("c06", "科目名称", "项目", 140),
        num("c07", "借方", "期初余额"),
        num("c08", "贷方", "期初余额"),
        num("c09", "借方", "本期发生额"),
        num("c10", "贷方", "本期发生额"),
        num("c11", "借方", "本年累计"),
        num("c12", "贷方", "本年累计"),
        num("c13", "贷方", "期末余额"),
        num("c14", "借方", "期末余额"),
        text("c15", "客户", "项目", 160),
      ];
    case "PREPAY":
      return [
        text("c01", "项目代码", "项目", 110),
        text("c02", "费用主管部门", "项目", 140),
        text("c03", "项目代码2", "项目", 120),
        text("c04", "项目代码3", "项目", 120),
        text("c05", "成本核算项目", "项目", 180),
        text("c06", "客户", "项目", 160),
        text("c07", "科目代码", "项目", 110),
        text("c08", "科目名称", "项目", 140),
        num("c09", "借方", "期初余额"),
        num("c10", "贷方", "期初余额"),
        num("c11", "借方", "本期发生额"),
        num("c12", "贷方", "本期发生额"),
        num("c13", "借方", "本年累计"),
        num("c14", "贷方", "本年累计"),
        num("c15", "借方", "期末余额"),
        num("c16", "贷方", "期末余额"),
      ];
    default: {
      const _never: never = code;
      return _never;
    }
  }
}
