import { useEffect, useState, type MutableRefObject } from "react"
import { useTranslation } from "react-i18next"
import { TriangleAlert } from "lucide-react"
import type { FormPolicy } from "@/features/form"
import { api } from "@/lib/axios"

type Props = {
  warning: MutableRefObject<string | undefined>
  id: string
  start: string
  end: string
  projectId?: string
  shiftId?: string
}

type Limit = {
  policy: FormPolicy | null
  exceeded: boolean
  periodStart: string | null
  used: number | null
  requested: number | null
}

export function RequestLimitNotice({
  id,
  start,
  end,
  projectId,
  shiftId,
  warning,
}: Props) {
  const { t, i18n } = useTranslation("common", { keyPrefix: "submission" })
  const { t: label } = useTranslation("common", {
    keyPrefix: "manager.catalog.policy",
  })
  const [result, setResult] = useState<Limit>()
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    warning.current = undefined
    setResult(undefined)
    setFailed(false)
    if (!id) return
    const controller = new AbortController()
    const timer = window.setTimeout(async () => {
      try {
        const response = await api.get<Limit>("/requests/limit", {
          params: {
            formId: id,
            startAt: start ? start + ":00+07:00" : undefined,
            endAt: end ? end + ":00+07:00" : undefined,
            projectId: projectId || undefined,
            shiftId: shiftId || undefined,
          },
          signal: controller.signal,
        })
        if (!controller.signal.aborted) setResult(response.data)
      } catch {
        if (!controller.signal.aborted) setFailed(true)
      }
    }, 300)
    return () => {
      window.clearTimeout(timer)
      controller.abort()
    }
  }, [id, start, end, projectId, shiftId, warning])

  const number = new Intl.NumberFormat(i18n.language, {
    maximumFractionDigits: 4,
  })
  const policy = result?.policy
  const unit = policy?.limitUnit ? label(policy.limitUnit) : ""
  const summary =
    result?.exceeded &&
    result.used != null &&
    result.requested != null &&
    policy?.limitValue != null
      ? t("submittedOverLimit", {
          total: number.format(result.used + result.requested),
          limit: number.format(policy.limitValue),
          unit: unit.toLocaleLowerCase(i18n.language),
          date: new Date(result.periodStart + "T00:00:00").toLocaleDateString(
            i18n.language
          ),
        })
      : undefined

  useEffect(() => {
    warning.current = summary
  }, [warning, summary])

  if (failed) return <p role="status">{t("limitUnavailable")}</p>
  if (!policy) return null
  const period = policy.limitPeriod ? label(policy.limitPeriod) : ""
  return (
    <div
      role="status"
      className="grid gap-1 border-l-2 bg-muted p-3 wrap-anywhere"
    >
      {policy.description && (
        <p className="whitespace-pre-wrap">{policy.description}</p>
      )}
      {policy.limitValue != null ? (
        <p>
          {label("limitValue")}: {number.format(policy.limitValue)} {unit}
          {period && ` · ${period}`}
        </p>
      ) : (
        <p>{[unit, period].filter(Boolean).join(" · ")}</p>
      )}
      {result.exceeded && result.used != null && result.requested != null && (
        <div className="flex items-start gap-2 font-medium">
          <TriangleAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
          <p>
            {t("limitExceeded", {
              used: number.format(result.used),
              requested: number.format(result.requested),
              total: number.format(result.used + result.requested),
              unit: unit.toLocaleLowerCase(i18n.language),
              date: new Date(
                result.periodStart + "T00:00:00"
              ).toLocaleDateString(i18n.language),
            })}
          </p>
        </div>
      )}
      {policy.legalBasis && (
        <p className="text-muted-foreground">
          {label("legalBasis")}: {policy.legalBasis}
        </p>
      )}
    </div>
  )
}
