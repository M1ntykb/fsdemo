export type FlowNodeCode = "SUBMIT" | "OPS" | "MANAGER" | "REVIEW" | "DEPUTY" | "LOCK";
export type FlowAction = "SUBMIT" | "AGREE" | "RETURN" | "LOCK" | "TRANSFER" | "WITHDRAW";
export type FlowState = "done" | "current" | "wait";

export function asFlowNode(value: string | null | undefined): FlowNodeCode | null {
  switch (value) {
    case "SUBMIT":
    case "OPS":
    case "MANAGER":
    case "REVIEW":
    case "DEPUTY":
    case "LOCK":
      return value;
    default:
      return null;
  }
}

export function isAgreeNode(value: string | null | undefined): boolean {
  const node = asFlowNode(value);
  switch (node) {
    case "OPS":
    case "MANAGER":
    case "REVIEW":
    case "DEPUTY":
      return true;
    case "SUBMIT":
    case "LOCK":
    case null:
      return false;
    default: {
      const unknown: never = node;
      return unknown;
    }
  }
}

export function asFlowAction(value: string | null | undefined): FlowAction | null {
  switch (value) {
    case "SUBMIT":
    case "AGREE":
    case "RETURN":
    case "LOCK":
    case "TRANSFER":
    case "WITHDRAW":
      return value;
    default:
      return null;
  }
}

export function flowActionLabel(action: FlowAction): string {
  switch (action) {
    case "SUBMIT":
      return "提交";
    case "AGREE":
      return "同意";
    case "RETURN":
      return "退回";
    case "LOCK":
      return "通过";
    case "TRANSFER":
      return "转交";
    case "WITHDRAW":
      return "撤回";
    default: {
      const unknown: never = action;
      return unknown;
    }
  }
}

export function flowStateLabel(state: FlowState): string {
  switch (state) {
    case "done":
      return "";
    case "current":
      return "进行中";
    case "wait":
      return "";
    default: {
      const unknown: never = state;
      return unknown;
    }
  }
}

export function asFlowState(value: string | null | undefined): FlowState {
  switch (value) {
    case "done":
    case "current":
    case "wait":
      return value;
    default:
      return "wait";
  }
}
