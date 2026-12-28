import { useEffect, useState, type MutableRefObject } from "react"
import { useTranslation } from "react-i18next"
import { TriangleAlert } from "lucide-react"
import type { FormPolicy } from "@/features/form"
import { api } from "@/lib/axios"
import { cn } from "@/lib/utils"

type Props = {
  warning: MutableRefObject<string | undefined>
  id: string
  leave: boolean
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
  leave,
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
        if (controller.signal.aborted) return
        // Keep the previous notice until now so the form does not jump on every change.
        setResult(response.data)
        setFailed(false)
      } catch {
        if (controller.signal.aborted) return
        setResult(undefined)
        setFailed(true)
      }
    }, 300)
    return () => {
      window.clearTimeout(timer)
      controller.abort()
    }
  }, [id, start, end, projectId, shiftId, warning])

  const number = new Intl.NumberFormat(i18n.language, {
    maximumFractionDigits: 2,
  })
  const policy = result?.policy
  const unit = policy?.limitUnit
    ? label(policy.limitUnit).toLocaleLowerCase(i18n.language)
    : ""
  // Part of a day counts as a whole day. toFixed drops division noise first.
  const round = (value: number) =>
    policy?.limitUnit === "DAY" ? Math.ceil(Number(value.toFixed(6))) : value
  const amount = (value: number) => `${number.format(value)} ${unit}`
  const over =
    result?.exceeded &&
    result.used != null &&
    result.requested != null &&
    policy?.limitValue != null
      ? {
          used: round(result.used),
          requested: round(result.requested),
          total: round(result.used) + round(result.requested),
          limit: policy.limitValue,
          date: new Date(result.periodStart + "T00:00:00").toLocaleDateString(
            i18n.language
          ),
        }
      : undefined
  const summary =
    over &&
    t("submittedOverLimit", {
      total: number.format(over.total),
      limit: number.format(over.limit),
      unit,
      date: over.date,
    })

  useEffect(() => {
    warning.current = summary
  }, [warning, summary])

  if (failed) return <p role="status">{t("limitUnavailable")}</p>
  if (!policy) return null
  const period = policy.limitPeriod ? label(policy.limitPeriod) : ""
  return (
    <div
      role="status"
      className={cn(
        "grid gap-3 border bg-card p-4 text-sm wrap-anywhere",
        over && "border-amber-500/60"
      )}
    >
      {over && (
        <>
          <p className="flex items-center gap-2 text-base font-semibold text-amber-700 dark:text-amber-400">
            <TriangleAlert className="size-5 shrink-0" aria-hidden />
            {t("limitOver", { amount: amount(over.total - over.limit) })}
          </p>
          <dl className="grid grid-cols-3 divide-x border-y py-3 text-center">
            {(["used", "requested", "total"] as const).map((key) => (
              <div key={key} className="grid gap-1 px-2">
                <dt className="text-xs text-muted-foreground">
                  {t(`limitAmounts.${key}`)}
                </dt>
                <dd className="text-base font-semibold tabular-nums">
                  {amount(over[key])}
                </dd>
              </div>
            ))}
          </dl>
        </>
      )}
      <div className="grid gap-1 text-muted-foreground">
        <p className="text-foreground">
          {policy.limitValue != null &&
            `${label("limitValue")}: ${amount(policy.limitValue)}`}
          {policy.limitValue != null && period && " · "}
          {period}
          {over && ` (${t("limitFrom", { date: over.date })})`}
        </p>
        {policy.description && (
          <p className="whitespace-pre-wrap">{policy.description}</p>
        )}
        {policy.legalBasis && (
          <p>
            {label("legalBasis")}: {policy.legalBasis}
          </p>
        )}
        {over && <p>{t(leave ? "limitLeaveUnpaid" : "limitStillAllowed")}</p>}
      </div>
    </div>
  )
}
