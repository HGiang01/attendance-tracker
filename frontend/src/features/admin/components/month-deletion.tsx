import { useState } from "react"
import { Trash2, TriangleAlert } from "lucide-react"
import { useTranslation } from "react-i18next"
import { ConfirmDialog } from "@/components/shared/confirm-dialog"
import { Button } from "@/components/ui/button"
import { Field, FieldLabel } from "@/components/ui/field"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { toast } from "@/components/ui/sonner"
import { adminErrorKey } from "../admin-error"
import { useDeleteMonthData, useMonthData } from "../api/month-data"
import { displayMonth, endedMonths } from "../month-format"
import { LoadState } from "./load-state"
import { RemainingFiles } from "./remaining-files"

const counts = [
  "workDays",
  "schedules",
  "events",
  "requests",
  "pendingRequests",
  "approvals",
  "files",
] as const

export function MonthDeletion() {
  const { t } = useTranslation("admin")
  const [months] = useState(() =>
    endedMonths(
      new Intl.DateTimeFormat("sv-SE", {
        timeZone: "Asia/Ho_Chi_Minh",
      }).format(new Date()),
      60
    )
  )
  const [month, setMonth] = useState(months[0])
  const [typed, setTyped] = useState("")
  const data = useMonthData(month)
  const deletion = useDeleteMonthData()
  const name = displayMonth(month)
  const isEmpty = !!data.data && counts.every((key) => !data.data[key])

  function confirm() {
    deletion.mutate(
      { month, confirmation: typed.trim() },
      {
        onSuccess: () => {
          setTyped("")
          toast.success(t("deletion.done", { month: name }))
        },
        onError: (error) => toast.error(t(adminErrorKey(error))),
      }
    )
  }

  return (
    <>
      <RemainingFiles />
      <div className="grid flex-1 gap-3 sm:gap-5 lg:grid-cols-5">
        <section className="flex flex-col gap-4 border bg-card p-4 sm:p-6 lg:col-span-3">
          <Field className="flex-none">
            <FieldLabel htmlFor="month">{t("deletion.month")}</FieldLabel>
            <NativeSelect
              id="month"
              className="w-full [&_select]:h-10"
              value={month}
              disabled={deletion.isPending}
              onChange={(event) => {
                setMonth(event.target.value)
                setTyped("")
              }}
            >
              {months.map((item) => (
                <NativeSelectOption key={item} value={item}>
                  {displayMonth(item)}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          </Field>
          {!data.data ? (
            <LoadState
              failed={data.isError}
              onRetry={() => void data.refetch()}
            />
          ) : (
            <dl className="grid flex-1 auto-rows-fr grid-cols-2 gap-px border bg-border sm:grid-cols-3">
              {counts.map((key) => (
                <div
                  key={key}
                  className="flex flex-col-reverse justify-center gap-1 bg-card p-3 last:col-span-full sm:p-4"
                >
                  <dt className="text-xs text-muted-foreground sm:text-sm">
                    {t(`fields.${key}`)}
                  </dt>
                  <dd className="text-xl font-semibold tabular-nums sm:text-2xl">
                    {data.data[key]}
                  </dd>
                </div>
              ))}
            </dl>
          )}
        </section>
        {isEmpty && (
          <section
            role="status"
            className="grid content-center gap-2 border bg-card p-4 sm:p-6 lg:col-span-2"
          >
            <p className="font-semibold">
              {t("deletion.empty", { month: name })}
            </p>
            <p className="text-sm text-muted-foreground">
              {t("deletion.emptyHint")}
            </p>
          </section>
        )}
        {data.data && !isEmpty && (
          <section className="flex flex-col gap-4 border bg-card p-4 sm:p-6 lg:col-span-2">
            <div
              role="note"
              className="flex flex-1 items-center gap-4 border border-destructive p-4 text-sm text-destructive lg:p-6 lg:text-base"
            >
              <TriangleAlert aria-hidden className="size-5 shrink-0" />
              <ul className="grid gap-2 lg:gap-5">
                <li>{t("deletion.permanent")}</li>
                <li>{t("deletion.leave")}</li>
                <li>{t("deletion.spanning")}</li>
                {data.data.pendingRequests > 0 && (
                  <li>
                    {t("deletion.pending", {
                      count: data.data.pendingRequests,
                    })}
                  </li>
                )}
              </ul>
            </div>
            <Field className="flex-none">
              <FieldLabel htmlFor="confirmation">
                {t("deletion.type", { month: name })}
              </FieldLabel>
              <Input
                id="confirmation"
                className="h-10"
                autoComplete="off"
                placeholder={name}
                value={typed}
                disabled={deletion.isPending}
                onChange={(event) => setTyped(event.target.value)}
              />
            </Field>
            <ConfirmDialog
              title={t("deletion.submit", { month: name })}
              description={t("deletion.confirm", { month: name })}
              destructive
              onConfirm={confirm}
              trigger={
                <Button
                  variant="destructive"
                  className="h-10"
                  disabled={typed.trim() !== name || deletion.isPending}
                >
                  <Trash2 />
                  {t("deletion.submit", { month: name })}
                </Button>
              }
            />
          </section>
        )}
      </div>
    </>
  )
}
