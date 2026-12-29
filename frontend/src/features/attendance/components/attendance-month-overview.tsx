import { useState } from "react"
import { format } from "date-fns"
import { Download } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover"
import { toast } from "@/components/ui/sonner"
import {
  useAttendanceMonthTotals,
  useExportAttendanceMonth,
  type AttendanceMonthTotals,
  type AttendanceFilters,
} from "../api/use-attendance-month"
import { AttendanceDateFilter } from "./attendance-date-filter"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { attendanceColors } from "../attendance-colors"
import { formatAttendanceHours, getWorkDayAxisTicks } from "../attendance-hours"
import {
  AttendanceMonthPicker,
  useAttendanceMonthSelection,
} from "./attendance-month-picker"

export function AttendanceMonthOverview({ managerId }: { managerId: string }) {
  const [month, setMonth] = useAttendanceMonthSelection()
  return (
    <FilteredAttendance
      key={managerId + format(month, "yyyy-MM")}
      managerId={managerId}
      month={month}
      onMonthChange={setMonth}
    />
  )
}

function FilteredAttendance({
  managerId,
  month,
  onMonthChange,
}: {
  managerId: string
  month: Date
  onMonthChange: (month: Date) => void
}) {
  const { t } = useTranslation("attendance")
  const [filters, setFilters] = useState<AttendanceFilters>({})
  const query = useAttendanceMonthTotals(
    managerId,
    format(month, "yyyy-MM"),
    filters
  )
  const exportMonth = useExportAttendanceMonth()
  const users = query.data?.users ?? []
  const names = new Set<string>()
  const duplicateNames = new Set<string>()
  for (const user of users) {
    if (names.has(user.fullName)) duplicateNames.add(user.fullName)
    names.add(user.fullName)
  }
  const filtered = Object.values(filters).some(Boolean)
  return (
    <div className="grid w-full min-w-0 grid-cols-1 gap-4">
      <Card className="min-w-0">
        <CardHeader className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-h-8 items-center gap-3">
            <CardTitle>{t("overview.filters")}</CardTitle>
            {filtered && (
              <Button
                variant="outline"
                size="sm"
                className="justify-self-end"
                onClick={() => setFilters({})}
              >
                {t("overview.reset")}
              </Button>
            )}
          </div>
          <div className="flex flex-wrap items-center justify-center gap-3">
            <AttendanceMonthPicker month={month} onChange={onMonthChange} />
            <Button
              variant="outline"
              disabled={exportMonth.isPending}
              onClick={() =>
                exportMonth.mutate(format(month, "yyyy-MM"), {
                  onError: () => toast.error(t("overview.exportError")),
                })
              }
            >
              <Download />
              {t("overview.export")}
            </Button>
          </div>
        </CardHeader>
        <CardContent>
          <div className="grid grid-cols-2 items-end gap-3 md:grid-cols-3">
            <AttendanceDateFilter
              month={month}
              filters={filters}
              onChange={setFilters}
            />
            <label className="grid min-w-0 gap-1.5 text-sm font-medium">
              {t("calendar.project")}
              <NativeSelect
                className="w-full min-w-0 [&_select]:h-10"
                value={filters.projectId ?? ""}
                onChange={(event) =>
                  setFilters({
                    ...filters,
                    projectId: event.target.value || undefined,
                  })
                }
              >
                <NativeSelectOption value="">
                  {t("overview.allProjects")}
                </NativeSelectOption>
                {query.data?.projects.map((project) => (
                  <NativeSelectOption value={project.id} key={project.id}>
                    {project.name}
                  </NativeSelectOption>
                ))}
              </NativeSelect>
            </label>
            <label className="grid min-w-0 gap-1.5 text-sm font-medium">
              {t("overview.people")}
              <NativeSelect
                className="w-full min-w-0 [&_select]:h-10"
                value={filters.userId ?? ""}
                onChange={(event) =>
                  setFilters({
                    ...filters,
                    userId: event.target.value || undefined,
                  })
                }
              >
                <NativeSelectOption value="">
                  {t("overview.allUsers")}
                </NativeSelectOption>
                {users.map((user) => (
                  <NativeSelectOption value={user.id} key={user.id}>
                    {user.fullName}
                    {duplicateNames.has(user.fullName) &&
                      " · " + user.id.slice(-8)}
                  </NativeSelectOption>
                ))}
              </NativeSelect>
            </label>
          </div>
        </CardContent>
      </Card>
      {query.isPending || query.isPlaceholderData ? (
        <p role="status">{t("calendar.loading")}</p>
      ) : query.isError ? (
        <div className="flex items-center gap-3" role="alert">
          {t("summary.error")}
          <Button variant="outline" onClick={() => query.refetch()}>
            {t("retry")}
          </Button>
        </div>
      ) : (
        <>
          <AttendanceTotals users={query.data.totals} />
          <Card className="min-w-0">
            <CardHeader>
              <CardTitle>{t("overview.title")}</CardTitle>
            </CardHeader>
            <CardContent className="min-w-0">
              {query.data.totals.length ? (
                <MonthlyWorkDaysChart users={query.data.totals} />
              ) : (
                <p role="status">
                  {t(filtered ? "overview.noResults" : "overview.empty")}
                </p>
              )}
            </CardContent>
          </Card>
        </>
      )}
    </div>
  )
}

function AttendanceTotals({ users }: { users: AttendanceMonthTotals[] }) {
  const { t } = useTranslation("attendance")
  const total = users.reduce((sum, row) => sum + row.workDays, 0)
  const overtime = users.reduce((sum, row) => sum + row.overtimeHours, 0)

  return (
    <Card>
      <CardHeader>
        <CardTitle>{t("overview.summary")}</CardTitle>
      </CardHeader>
      <CardContent>
        <dl className="grid grid-cols-3 gap-3 text-xs tabular-nums sm:text-sm">
          {[
            { label: t("overview.people"), value: users.length },
            {
              label: t("overview.total"),
              value: total,
              color: attendanceColors.regularHours,
            },
            {
              label: t("summary.overtimeHours"),
              value: formatAttendanceHours(overtime),
              color: attendanceColors.overtimeHours,
            },
          ].map(({ label, value, color }) => (
            <div key={label} className="grid content-between gap-1">
              <dt className="flex items-center gap-1.5 text-muted-foreground">
                {color && (
                  <span
                    className="size-2.5 shrink-0"
                    style={{ backgroundColor: color }}
                  />
                )}
                {label}
              </dt>
              <dd className="text-lg font-semibold">{value}</dd>
            </div>
          ))}
        </dl>
      </CardContent>
    </Card>
  )
}

function MonthlyWorkDaysChart({ users }: { users: AttendanceMonthTotals[] }) {
  const { t } = useTranslation("attendance")
  const ticks = getWorkDayAxisTicks(
    users.reduce((max, row) => Math.max(max, row.workDays), 0)
  )
  const ceiling = ticks[ticks.length - 1]

  return (
    <section aria-label={t("overview.title")} className="tabular-nums">
      <div className="flex text-xs [--plot-height:14rem] lg:[--plot-height:22rem]">
        <div className="relative mt-14 h-(--plot-height) w-11 shrink-0 text-muted-foreground">
          {ticks.map((tick) => (
            <span
              key={tick}
              className="absolute right-2 translate-y-1/2"
              style={{ bottom: (tick / ceiling) * 100 + "%" }}
            >
              {tick}
            </span>
          ))}
        </div>
        <div className="min-w-0 flex-1 overflow-x-auto">
          <div
            className="relative flex pt-14"
            style={{ minWidth: users.length * 152 }}
          >
            <div
              aria-hidden
              className="absolute inset-x-0 top-14 h-(--plot-height)"
            >
              {ticks.map((tick) => (
                <div
                  key={tick}
                  className="absolute w-full border-t"
                  style={{ bottom: (tick / ceiling) * 100 + "%" }}
                />
              ))}
            </div>
            {users.map((row) => (
              <UserWorkDaysColumn key={row.id} row={row} ceiling={ceiling} />
            ))}
          </div>
        </div>
      </div>
      <p className="mt-4 text-xs text-muted-foreground">{t("overview.hint")}</p>
    </section>
  )
}

function UserWorkDaysColumn({
  row,
  ceiling,
}: {
  row: AttendanceMonthTotals
  ceiling: number
}) {
  const { t } = useTranslation("attendance")
  const { fullName, id, workDays, overtimeHours } = row
  const height = (workDays / ceiling) * 100 + "%"
  return (
    <Popover>
      <PopoverTrigger
        openOnHover
        className="relative flex min-w-0 flex-1 cursor-pointer flex-col items-center hover:bg-muted/40 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-ring"
      >
        <span className="relative flex h-(--plot-height) w-full flex-col items-center justify-end">
          <span
            className="absolute mb-1 flex flex-col items-center font-semibold whitespace-nowrap"
            style={{ bottom: height }}
          >
            <span className="text-sm">{workDays}</span>
            {overtimeHours > 0 && (
              <span style={{ color: attendanceColors.overtimeHours }}>
                (+{formatAttendanceHours(overtimeHours)})
              </span>
            )}
          </span>
          <span
            className="w-16"
            style={{
              height,
              backgroundColor: attendanceColors.regularHours,
            }}
          />
        </span>
        <span className="line-clamp-2 w-full px-2 py-3 text-center font-medium wrap-anywhere">
          {fullName}
        </span>
      </PopoverTrigger>
      <PopoverContent side="top" className="gap-1">
        <strong className="wrap-anywhere">{fullName}</strong>
        <span className="mb-2 font-mono text-xs text-muted-foreground select-all">
          ID {id}
        </span>
        {[
          [t("overview.workDays"), workDays],
          [t("summary.overtimeHours"), formatAttendanceHours(overtimeHours)],
        ].map(([label, value]) => (
          <div
            key={label}
            className="flex justify-between last:border-t last:pt-1 last:font-semibold"
          >
            <span>{label}</span>
            {value}
          </div>
        ))}
      </PopoverContent>
    </Popover>
  )
}
