import { addMonths, format, parseISO, startOfMonth } from "date-fns"
import { ChevronLeft, ChevronRight } from "lucide-react"
import { useState } from "react"
import { useTranslation } from "react-i18next"
import { Bar, BarChart, CartesianGrid, XAxis, YAxis } from "recharts"
import { Button } from "@/components/ui/button"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import {
  ChartContainer,
  ChartTooltip,
  type ChartConfig,
} from "@/components/ui/chart"
import {
  useAttendanceMonthSummary,
  type SummaryDay,
} from "../api/use-attendance-month"
import { attendanceColors as colors } from "../attendance-colors"
const segments = Object.keys(colors) as (keyof typeof colors)[]
const hourDomain: [number, number] = [4, 24]

function totalSeconds(day: SummaryDay, category: keyof typeof colors) {
  return day.ranges.reduce(
    (sum, range) =>
      range.category === category ? sum + range.durationSeconds : sum,
    0
  )
}

function duration(seconds: number) {
  const minutes = Math.floor(seconds / 60)
  return minutes % 60
    ? `${Math.floor(minutes / 60)}h ${String(minutes % 60).padStart(2, "0")}`
    : `${minutes / 60}h`
}

export default function AttendanceMonthSummary({ userId }: { userId: string }) {
  const { t, i18n } = useTranslation("attendance")
  const [month, setMonth] = useState(() =>
    startOfMonth(
      parseISO(
        new Intl.DateTimeFormat("sv-SE", {
          timeZone: "Asia/Ho_Chi_Minh",
        }).format(new Date())
      )
    )
  )
  const query = useAttendanceMonthSummary(userId, format(month, "yyyy-MM"))

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <CardTitle>{t("summary.title")}</CardTitle>
          <div className="flex items-center gap-2">
            <Button
              variant="outline"
              size="icon"
              aria-label={t("summary.previous")}
              onClick={() => setMonth(addMonths(month, -1))}
            >
              <ChevronLeft />
            </Button>
            <strong className="min-w-28 text-center capitalize tabular-nums">
              {month.toLocaleDateString(i18n.language, {
                month: "long",
                year: "numeric",
              })}
            </strong>
            <Button
              variant="outline"
              size="icon"
              aria-label={t("summary.next")}
              onClick={() => setMonth(addMonths(month, 1))}
            >
              <ChevronRight />
            </Button>
          </div>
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
          <DailyStack days={query.data} />
        )}
      </CardContent>
    </Card>
  )
}

function DailyStack({ days }: { days: SummaryDay[] }) {
  const { t, i18n } = useTranslation("attendance")
  const config: ChartConfig = {}
  const totals = segments.map((key) => {
    const label = t(`summary.${key}`)
    config[key] = { label, color: colors[key] }
    return {
      key,
      label,
      seconds: days.reduce((sum, day) => sum + totalSeconds(day, key), 0),
    }
  })
  const worked = days.reduce(
    (sum, day) =>
      sum +
      totalSeconds(day, "regularHours") +
      totalSeconds(day, "overtimeHours"),
    0
  )
  const modes = [
    ...new Set(days.map((day) => day.workMode).filter((mode) => mode !== null)),
  ]

  return (
    <div className="flex min-w-0 flex-col gap-4">
      <div className="flex flex-wrap items-baseline gap-2">
        <strong className="text-2xl tabular-nums">{duration(worked)}</strong>
        <span className="text-muted-foreground">{t("summary.worked")}</span>
      </div>
      <dl className="grid grid-cols-2 gap-3 border-y py-4 sm:grid-cols-4 lg:grid-cols-7">
        {totals.map(({ key, label, seconds }) => (
          <div key={key}>
            <dt className="flex items-center gap-2 text-xs text-muted-foreground">
              <span
                className="size-2.5 shrink-0"
                style={{ backgroundColor: colors[key] }}
              />
              {label}
            </dt>
            <dd className="mt-1 font-semibold tabular-nums">
              {duration(seconds)}
            </dd>
          </div>
        ))}
      </dl>
      {!totals.some((item) => item.seconds > 0) && (
        <p role="status">{t("summary.empty")}</p>
      )}
      <div
        className="overflow-x-auto"
        tabIndex={0}
        role="region"
        aria-label={t("summary.title")}
      >
        <ChartContainer
          config={config}
          className="aspect-auto h-80 w-full"
          style={{ minWidth: 48 + days.length * 30 }}
        >
          <BarChart
            data={days}
            accessibilityLayer
            margin={{ top: 8, right: 6, left: 0, bottom: 0 }}
          >
            <CartesianGrid vertical={false} />
            <YAxis
              width={40}
              domain={hourDomain}
              ticks={[4, 8, 12, 16, 20, 24]}
              interval={0}
              allowDataOverflow
              tickFormatter={(value) => value + "h"}
              axisLine={false}
              tickLine={false}
            />
            <XAxis
              dataKey="date"
              interval={0}
              height={50}
              tickLine={false}
              axisLine={false}
              tick={({ x, y, index }) => {
                const day = days[index]
                const mode = day.workMode
                  ? t(`calendar.shortMode.${day.workMode}`)
                  : "—"
                return (
                  <text x={x} y={y} textAnchor="middle">
                    <tspan x={x} dy={14} className="fill-foreground">
                      {day.date.slice(-2)}
                    </tspan>
                    <tspan x={x} dy={18} className="text-[10px]">
                      {mode}
                    </tspan>
                  </text>
                )
              }}
            />
            <ChartTooltip
              isAnimationActive={false}
              cursor={{ fill: "var(--muted)" }}
              content={({ active, payload }) => {
                const day = payload?.[0]?.payload as SummaryDay | undefined
                if (!active || !day) return null
                return (
                  <div className="grid min-w-44 gap-2 border bg-popover p-3 text-popover-foreground shadow-md">
                    <strong>
                      {parseISO(day.date).toLocaleDateString(i18n.language)} ·{" "}
                      {day.workMode
                        ? t(`calendar.mode.${day.workMode}`)
                        : day.status
                          ? t(`calendar.status.${day.status}`)
                          : t("summary.noData")}
                    </strong>
                    {totals.map(
                      ({ key, label }) =>
                        totalSeconds(day, key) > 0 && (
                          <div key={key} className="flex items-center gap-2">
                            <span
                              className="size-2"
                              style={{ backgroundColor: colors[key] }}
                            />
                            {label}
                            <strong className="ml-auto tabular-nums">
                              {duration(totalSeconds(day, key))}
                            </strong>
                          </div>
                        )
                    )}
                  </div>
                )
              }}
            />
            <Bar
              dataKey={() => hourDomain}
              maxBarSize={22}
              isAnimationActive={false}
              shape={({ x, y, width, height, index }) => {
                const [first, last] = hourDomain
                const pixelsPerSecond = height / ((last - first) * 3600)
                return (
                  <g>
                    {days[index].ranges.map(
                      ({ category, startSecond, durationSeconds }) =>
                        startSecond == null ? null : (
                          <rect
                            key={`${category}-${startSecond}`}
                            x={x}
                            y={
                              y +
                              (last * 3600 - startSecond - durationSeconds) *
                                pixelsPerSecond
                            }
                            width={width}
                            height={durationSeconds * pixelsPerSecond}
                            fill={colors[category]}
                          />
                        )
                    )}
                  </g>
                )
              }}
            />
          </BarChart>
        </ChartContainer>
      </div>
      <div className="flex flex-wrap gap-x-5 gap-y-1 text-xs">
        {modes.map((mode) => (
          <span key={mode}>
            <strong>{t(`calendar.shortMode.${mode}`)}</strong> ·{" "}
            {t(`calendar.mode.${mode}`)}
          </span>
        ))}
      </div>
      <p className="text-xs text-muted-foreground">{t("summary.note")}</p>
    </div>
  )
}
