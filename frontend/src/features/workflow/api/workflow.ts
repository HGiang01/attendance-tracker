import { api } from "@/lib/axios"

export type WorkflowStep = {
  stepType: "COUNT" | "DURATION" | "LEVEL"
  compareOperator: string | null
  threshold: number | string | null
  approvalLevel: number
}
export type WorkflowConfig = {
  workflowId: string | null
  name: string
  rules: WorkflowStep[]
}

export async function workflowConfig(id: string, draft?: WorkflowConfig) {
  const url = "/workflows/" + id
  return (
    draft
      ? await api.put<WorkflowConfig>(url, draft)
      : await api.get<WorkflowConfig>(url)
  ).data
}
