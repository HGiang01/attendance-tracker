import { format, lastDayOfMonth, parseISO, startOfMonth } from "date-fns"
import { useState } from "react"
import { enUS, vi } from "react-day-picker/locale"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Calendar, CalendarDayButton } from "@/components/ui/calendar"
import { cn } from "@/lib/utils"
import { useAttendanceMonth } from "../api/use-attendance-month"
import { AttendanceDayDetails } from "./attendance-day-details"

const markers = {
  PENDING: "border border-current",
  IN_PROGRESS: "bg-sidebar-primary",
  INCOMPLETE: "bg-violet-500",
  COMPLETED: "bg-emerald-500",
  LEAVE: "bg-amber-500",
}

function todayInVietnam() {
  return parseISO(
    new Intl.DateTimeFormat("sv-SE", {
      timeZone: "Asia/Ho_Chi_Minh",
    }).format(new Date())
  )
}

export function AttendanceCalendar({ userId }: { userId: string }) {
  const { t, i18n } = useTranslation("attendance")
  const locale = i18n.resolvedLanguage === "vi" ? vi : enUS
  const today = todayInVietnam()
  const [month, setMonth] = useState(() => startOfMonth(today))
  const [selected, setSelected] = useState<Date | undefined>(today)
  const hours = new Intl.NumberFormat(locale.code, { maximumFractionDigits: 2 })
  const query = useAttendanceMonth(userId, format(month, "yyyy-MM"))
  const days = new Map(query.data?.map((day) => [day.date, day]))
  const date = selected && format(selected, "yyyy-MM-dd")

  return (
    <div
      className={cn(
        "grid items-start gap-4 md:gap-5",
        date && "md:grid-cols-2"
      )}
    >
      <section className="mx-auto w-full max-w-lg min-w-0 border bg-card p-2 sm:p-4">
        <Calendar
          mode="single"
          className="w-full [--cell-size:min(2rem,9vw)] sm:[--cell-size:2.5rem]"
          classNames={{
            root: "w-full",
            day: "group/day relative min-w-0 flex-1 p-0 text-center",
            caption_label: "font-semibold capitalize",
          }}
          weekStartsOn={1}
          showOutsideDays={false}
          locale={locale}
          today={today}
          month={month}
          onMonthChange={(next) => {
            setMonth(next)
            setSelected(next < month ? lastDayOfMonth(next) : startOfMonth(next))
          }}
          selected={selected}
          onSelect={setSelected}
          components={{
            DayButton: (props) => {
              const key = format(props.day.date, "yyyy-MM-dd")
              const day = days.get(key)
              const status = day && t(`calendar.status.${day.status}`)
              const mode = day?.workMode && t(`calendar.mode.${day.workMode}`)
              const worked = day && hours.format(day.workedHours) + "h"
              const description = [status, mode, worked]
                .filter(Boolean)
                .join(" · ")
              return (
                <CalendarDayButton
                  {...props}
                  className="aspect-auto h-16 min-w-0 justify-start gap-1 px-0 pt-2 transition-none sm:h-18"
                  locale={locale}
                  aria-label={[props["aria-label"], description]
                    .filter(Boolean)
                    .join(", ")}
                  title={description || undefined}
                >
                  <strong className="font-medium">{props.children}</strong>
                  {day && (
                    <>
                      <i
                        aria-hidden
                        className={cn(
                          "absolute top-1 right-0.5 size-1.5 rounded-full sm:right-1",
                          markers[day.status]
                        )}
                      />
                      <small className="text-[10px] font-semibold tabular-nums sm:text-xs">
                        {worked}
                      </small>
                      <small className="text-[10px] font-medium sm:text-xs">
                        {day.workMode
                          ? t(`calendar.shortMode.${day.workMode}`)
                          : "—"}
                      </small>
                    </>
                  )}
                </CalendarDayButton>
              )
            },
          }}
        />
        <div className="mt-2 flex flex-wrap items-center justify-center gap-x-4 gap-y-2 border-t px-1 pt-3 pb-1 text-xs text-muted-foreground">
          {Object.entries(markers).map(([status, style]) => (
            <span key={status} className="flex items-center gap-1.5">
              <i aria-hidden className={cn("size-2 rounded-full", style)} />
              {t(`calendar.status.${status as keyof typeof markers}`)}
            </span>
          ))}
        </div>
        <div className="flex flex-wrap justify-center gap-x-3 gap-y-1 py-1 text-xs text-muted-foreground">
          {(["OFFICE", "FIELD", "BUSINESS_TRIP", "OVERTIME"] as const).map(
            (mode) => (
              <span key={mode}>
                <b className="text-foreground">
                  {t(`calendar.shortMode.${mode}`)}
                </b>{" "}
                · {t(`calendar.mode.${mode}`)}
              </span>
            )
          )}
        </div>
        <div
          role="status"
          className="mt-2 text-center text-sm text-muted-foreground"
        >
          {query.isPending ? (
            t("calendar.loading")
          ) : query.isError ? (
            <div className="flex flex-wrap items-center justify-center gap-2">
              {t("calendar.error")}
              <Button
                variant="outline"
                size="sm"
                onClick={() => query.refetch()}
              >
                {t("retry")}
              </Button>
            </div>
          ) : !days.size ? (
            t("calendar.empty")
          ) : (
            !date && t("calendar.pick")
          )}
        </div>
      </section>
      {date && (
        <AttendanceDayDetails
          key={date}
          userId={userId}
          date={date}
          summary={days.get(date)}
          loadingMonth={query.isPending}
        />
      )}
    </div>
  )
}
