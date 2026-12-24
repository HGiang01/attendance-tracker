import { useQuery } from "@tanstack/react-query"
import type { Form } from "@/lib/form-categories"
export type { Form } from "@/lib/form-categories"
import { api } from "@/lib/axios"

export const policyChoices = {
  limitUnit: ["MINUTE", "HOUR", "DAY", "COUNT"],
  limitPeriod: [
    "PER_EVENT",
    "PER_DAY",
    "PER_WEEK",
    "PER_MONTH",
    "PER_YEAR",
    "PER_5_YEARS",
    "BY_AGREEMENT",
  ],
} as const

export type FormPolicy = {
  description: string | null
  limitValue: number | null
  limitUnit: (typeof policyChoices.limitUnit)[number] | null
  limitPeriod: (typeof policyChoices.limitPeriod)[number] | null
  legalBasis: string | null
}

export const unitsByFormType: Record<
  Form["type"],
  NonNullable<FormPolicy["limitUnit"]>[]
> = {
  LEAVE: ["HOUR", "DAY", "COUNT"],
  LATE_EARLY: ["MINUTE", "HOUR", "COUNT"],
  ATTENDANCE_ADJUSTMENT: ["COUNT"],
  BUSINESS_TRIP: ["DAY", "COUNT"],
  FIELD: ["HOUR", "DAY", "COUNT"],
  OVERTIME: ["MINUTE", "HOUR", "COUNT"],
}

export function useFormDetails(id?: string) {
  return useQuery({
    queryKey: ["form", id],
    enabled: !!id,
    queryFn: async ({ signal }) =>
      (
        await api.get<
          Form & { workflowName: string | null; policy?: FormPolicy | null }
        >("/forms/" + id, { signal })
      ).data,
    gcTime: 0,
    refetchOnWindowFocus: false,
  })
}

export function useForms(enabled = true, search = "") {
  return useQuery({
    enabled,
    queryKey: ["forms", search],
    queryFn: async ({ signal }) =>
      (
        await api.get<Form[]>("/forms", {
          signal,
          params: search ? { search } : undefined,
        })
      ).data,
  })
}
