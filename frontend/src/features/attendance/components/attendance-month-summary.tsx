import { lazy, Suspense } from "react"
import { format } from "date-fns"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import {
  useAttendanceMonthSummary,
  type MonthSummary,
} from "../api/use-attendance-month"
import {
  AttendanceMonthPicker,
  useAttendanceMonthSelection,
} from "./attendance-month-picker"

// Keep the request and totals available even when the chart bundle fails to load.
const AttendanceMonthChart = lazy(() =>
  import("./attendance-month-chart").catch(() => ({ default: ChartLoadError }))
)

function ChartLoadError() {
  const { t } = useTranslation("attendance")
  return (
    <div role="alert" className="flex items-center gap-3">
      {t("summary.chartError")}
      <Button variant="outline" onClick={() => window.location.reload()}>
        {t("summary.reload")}
      </Button>
    </div>
  )
}

export function AttendanceMonthSummary({ userId }: { userId: string }) {
  const { t } = useTranslation("attendance")
  const [month, setMonth] = useAttendanceMonthSelection()
  const query = useAttendanceMonthSummary(userId, format(month, "yyyy-MM"))

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <CardTitle>{t("summary.title")}</CardTitle>
          <AttendanceMonthPicker month={month} onChange={setMonth} />
        </div>
      </CardHeader>
      <CardContent>
        {query.isPending ? (
          <p role="status">{t("calendar.loading")}</p>
        ) : query.isError ? (
          <div className="flex items-center gap-3" role="alert">
            {t("summary.error")}
            <Button variant="outline" onClick={() => query.refetch()}>
              {t("retry")}
            </Button>
          </div>
        ) : (
          <MonthResults {...query.data} />
        )}
      </CardContent>
    </Card>
  )
}

function MonthResults({
  days,
  completedDays,
  incompleteDays,
  leaveDays,
}: MonthSummary) {
  const { t } = useTranslation("attendance")
  const counts = [
    [t("summary.completedDays"), completedDays],
    [t("summary.incompleteDays"), incompleteDays],
    [t("summary.leaveDays"), leaveDays],
  ] as const
  return (
    <div className="flex min-w-0 flex-col gap-4">
      <dl className="grid grid-cols-3 divide-x">
        {counts.map(([label, count]) => (
          <div
            key={label}
            className="flex flex-col-reverse justify-end gap-1 px-2 first:pl-0 sm:flex-row-reverse sm:items-baseline sm:gap-2 sm:px-5"
          >
            <dt className="text-sm text-muted-foreground">{label}</dt>
            <dd className="text-2xl font-bold tabular-nums">{count}</dd>
          </div>
        ))}
      </dl>
      <Suspense fallback={<p role="status">{t("calendar.loading")}</p>}>
        <AttendanceMonthChart days={days} />
      </Suspense>
    </div>
  )
}
