import { format, parseISO } from "date-fns"
import {
  AttendanceMonthPicker,
  useAttendanceMonthSelection,
} from "./attendance-month-picker"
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
  type MonthSummary,
  type SummaryDay,
} from "../api/use-attendance-month"
import { attendanceColors as colors, punchGrade } from "../attendance-colors"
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
          <DailyStack {...query.data} />
        )}
      </CardContent>
    </Card>
  )
}

function DailyStack({
  days,
  completedDays,
  incompleteDays,
  leaveDays,
}: MonthSummary) {
  const { t, i18n } = useTranslation("attendance")
  const config: ChartConfig = {}
  const legend = segments.map((key) => {
    const label = t(`summary.${key}`)
    config[key] = { label, color: colors[key] }
    return { key, label }
  })
  const counts = [
    [t("summary.completedDays"), completedDays],
    [t("summary.incompleteDays"), incompleteDays],
    [t("summary.leaveDays"), leaveDays],
  ] as const
  const modes = [
    ...new Set(days.map((day) => day.workMode).filter((mode) => mode !== null)),
  ]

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
      <ul className="grid grid-cols-2 gap-3 border-y py-4 sm:grid-cols-4 lg:grid-cols-8">
        {legend.map(({ key, label }) => (
          <li
            key={key}
            className="flex items-center gap-2 text-xs text-muted-foreground"
          >
            <span
              className="size-2.5 shrink-0"
              style={{ backgroundColor: colors[key] }}
            />
            {label}
          </li>
        ))}
      </ul>
      {!days.some((day) => day.ranges.length > 0) && (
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
                    {(["CHECK_IN", "CHECK_OUT"] as const).map((eventType) => {
                      const entry = eventType === "CHECK_IN"
                      const status = entry
                        ? day.checkInStatus
                        : day.checkOutStatus
                      if (!status) return null
                      const grade = punchGrade({ eventType, status })
                      if (
                        day.ranges.some(
                          (range) => grade.label === `summary.${range.category}`
                        )
                      )
                        return null
                      return (
                        <div
                          key={eventType}
                          className="flex justify-between gap-3"
                        >
                          {t(entry ? "entry" : "leave")}
                          <span style={{ color: grade.color }}>
                            {t(grade.label)}
                          </span>
                        </div>
                      )
                    })}
                    {legend.map(
                      ({ key, label }) =>
                        day.ranges.some((range) => range.category === key) && (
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
