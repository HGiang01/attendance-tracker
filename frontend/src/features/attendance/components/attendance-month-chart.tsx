import { parseISO } from "date-fns"
import { useTranslation } from "react-i18next"
import { Bar, BarChart, CartesianGrid, XAxis, YAxis } from "recharts"
import {
  ChartContainer,
  ChartTooltip,
  type ChartConfig,
} from "@/components/ui/chart"
import type { SummaryDay } from "../api/use-attendance-month"
import { attendanceColors as colors, punchGrade } from "../attendance-colors"
const segments = Object.keys(colors) as (keyof typeof colors)[]
const hourDomain: [number, number] = [4, 24]
const hourTicks = [4, 8, 12, 16, 20, 24]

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

export default function AttendanceMonthChart({ days }: { days: SummaryDay[] }) {
  const { t, i18n } = useTranslation("attendance")
  const config: ChartConfig = {}
  const legend = segments.map((key) => {
    const label = t(`summary.${key}`)
    config[key] = { label, color: colors[key] }
    return { key, label }
  })
  const modes = [
    ...new Set(days.map((day) => day.workMode).filter((mode) => mode !== null)),
  ]

  return (
    <div className="flex min-w-0 flex-col gap-4">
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
      <div className="flex text-xs">
        {/* Outside the scroller so the hours stay visible. Matches the plot height of the chart. */}
        <div className="relative mt-2 h-65.5 w-10 shrink-0 text-muted-foreground tabular-nums">
          {hourTicks.map((hour) => (
            <span
              key={hour}
              className="absolute right-2 translate-y-1/2"
              style={{
                bottom:
                  ((hour - hourDomain[0]) / (hourDomain[1] - hourDomain[0])) *
                    100 +
                  "%",
              }}
            >
              {hour}h
            </span>
          ))}
        </div>
        <div
          className="min-w-0 flex-1 overflow-x-auto"
          tabIndex={0}
          role="region"
          aria-label={t("summary.title")}
        >
          <ChartContainer
            config={config}
            className="aspect-auto h-80 w-full"
            style={{ minWidth: 8 + days.length * 30 }}
          >
            <BarChart
              data={days}
              accessibilityLayer
              margin={{ top: 8, right: 6, left: 0, bottom: 0 }}
            >
              <CartesianGrid vertical={false} />
              <YAxis
                hide
                domain={hourDomain}
                ticks={hourTicks}
                interval={0}
                allowDataOverflow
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
                            (range) =>
                              grade.label === `summary.${range.category}`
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
                          day.ranges.some(
                            (range) => range.category === key
                          ) && (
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
