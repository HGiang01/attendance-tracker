import { useState } from "react"
import { format, parseISO } from "date-fns"
import { CalendarDays } from "lucide-react"
import { useTranslation } from "react-i18next"
import type { DateRange } from "react-day-picker"
import { enUS, vi } from "react-day-picker/locale"
import { Button } from "@/components/ui/button"
import { Calendar } from "@/components/ui/calendar"
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover"
import type { AttendanceFilters } from "../api/use-attendance-month"

type DateFilterProps = {
  month: Date
  filters: AttendanceFilters
  onChange: (filters: AttendanceFilters) => void
}

function isoDate(day: Date) {
  return format(day, "yyyy-MM-dd")
}

export function AttendanceDateFilter({
  month,
  filters,
  onChange,
}: DateFilterProps) {
  const { t, i18n } = useTranslation("attendance")
  const [open, setOpen] = useState(false)
  const [rangeMode, setRangeMode] = useState(false)
  const [days, setDays] = useState<Date[]>([])
  const [range, setRange] = useState<DateRange>()
  const locale = i18n.resolvedLanguage === "vi" ? vi : enUS
  const calendar = {
    month,
    startMonth: month,
    endMonth: month,
    hideNavigation: true,
    showOutsideDays: false,
    locale,
    weekStartsOn: 1,
    className: "[--cell-size:min(2.5rem,11vw)]",
  } as const
  const shortDate = (date: string) => format(parseISO(date), "dd/MM")
  let label = t("overview.fullMonth")
  if (filters.from && filters.to)
    label = shortDate(filters.from) + " – " + shortDate(filters.to)
  if (filters.dates?.length) label = filters.dates.map(shortDate).join(", ")

  function changeOpen(next: boolean) {
    if (next) {
      setRangeMode(Boolean(filters.from))
      setDays(filters.dates?.map((date) => parseISO(date)) ?? [])
      setRange(
        filters.from && filters.to
          ? { from: parseISO(filters.from), to: parseISO(filters.to) }
          : undefined
      )
    }
    setOpen(next)
  }

  function apply() {
    const other = { projectId: filters.projectId, userId: filters.userId }
    if (rangeMode && range?.from && range.to) {
      onChange({ ...other, from: isoDate(range.from), to: isoDate(range.to) })
    } else {
      onChange({
        ...other,
        dates: days.length ? days.map(isoDate).sort() : undefined,
      })
    }
    setOpen(false)
  }

  return (
    <div className="col-span-2 grid min-w-0 gap-1.5 text-sm font-medium md:col-span-1">
      {t("overview.dates")}
      <Popover open={open} onOpenChange={changeOpen}>
        <PopoverTrigger
          render={
            <Button
              variant="outline"
              className="h-10 w-full min-w-0 justify-between px-3 font-normal"
            />
          }
          aria-label={t("overview.dates") + " " + label}
        >
          <span className="truncate">{label}</span>
          <CalendarDays className="size-4 shrink-0" />
        </PopoverTrigger>
        <PopoverContent
          align="start"
          className="max-h-[var(--available-height)] w-auto max-w-[calc(100vw-1rem)] overflow-auto"
          aria-label={t("overview.dates")}
        >
          <div className="grid grid-cols-2 gap-1">
            <Button
              size="sm"
              variant={rangeMode ? "ghost" : "secondary"}
              aria-pressed={!rangeMode}
              onClick={() => setRangeMode(false)}
            >
              {t("overview.individual")}
            </Button>
            <Button
              size="sm"
              variant={rangeMode ? "secondary" : "ghost"}
              aria-pressed={rangeMode}
              onClick={() => setRangeMode(true)}
            >
              {t("overview.range")}
            </Button>
          </div>
          {rangeMode ? (
            <Calendar
              {...calendar}
              mode="range"
              min={1}
              resetOnSelect
              selected={range}
              onSelect={setRange}
            />
          ) : (
            <Calendar
              {...calendar}
              mode="multiple"
              selected={days}
              onSelect={(value) => setDays(value ?? [])}
            />
          )}
          <div className="flex justify-between gap-2 border-t pt-2">
            <Button
              variant="ghost"
              size="sm"
              onClick={() => {
                onChange({
                  projectId: filters.projectId,
                  userId: filters.userId,
                })
                setOpen(false)
              }}
            >
              {t("overview.fullMonth")}
            </Button>
            <Button
              size="sm"
              disabled={rangeMode && !range?.to}
              onClick={apply}
            >
              {t("overview.apply")}
            </Button>
          </div>
        </PopoverContent>
      </Popover>
    </div>
  )
}
