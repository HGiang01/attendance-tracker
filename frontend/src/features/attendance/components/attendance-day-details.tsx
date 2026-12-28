import { useQuery } from "@tanstack/react-query"
import { format, parseISO } from "date-fns"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { isAxiosError } from "@/lib/axios"
import type { DaySummary } from "../api/use-attendance-month"
import { attendanceDayOptions } from "../api/use-office-day"
import { punchGrade } from "../attendance-colors"
import { PunchPhoto } from "./attendance-photos"

const clock = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Asia/Ho_Chi_Minh",
  hour: "2-digit",
  minute: "2-digit",
})

type DayDetailsProps = {
  userId: string
  date: string
  summary?: DaySummary
  loadingMonth: boolean
}

export function AttendanceDayDetails({
  userId,
  date,
  summary,
  loadingMonth,
}: DayDetailsProps) {
  const { t } = useTranslation("attendance")
  // Overtime can still be recorded on a day of leave.
  const leave = summary?.status === "LEAVE" && !summary.workMode
  const { data, error, refetch } = useQuery({
    ...attendanceDayOptions(userId, date),
    enabled: !leave && !loadingMonth,
  })
  const code = isAxiosError(error) ? error.response?.data?.errorCode : null
  const status = data?.status ?? summary?.status
  const mode = data?.workMode ?? summary?.workMode
  const minutes =
    data?.workedMinutes ?? Math.round((summary?.workedHours ?? 0) * 60)

  return (
    <aside
      aria-live="polite"
      className="mx-auto w-full max-w-lg min-w-0 border bg-card p-4 sm:p-5"
    >
      <h3 className="border-b pb-3 font-semibold">
        {format(parseISO(date), "dd/MM/yyyy")}
      </h3>
      {status && (
        <div className="flex flex-wrap items-center justify-between gap-2 pt-4 text-sm">
          <span className="bg-muted px-2 py-1 font-medium">
            {t(`calendar.status.${status}`)}
          </span>
          {mode && <span>{t(`calendar.mode.${mode}`)}</span>}
        </div>
      )}
      {leave ? (
        <p className="pt-4 text-sm">{t("calendar.leave")}</p>
      ) : data ? (
        <>
          <dl className="grid gap-3 py-5 text-sm">
            {[
              [t("calendar.project"), data.project],
              [
                t("calendar.shift"),
                `${data.shift} · ${data.start.slice(0, 5)} – ${data.end.slice(0, 5)}`,
              ],
              [
                t("calendar.worked"),
                t("calendar.duration", {
                  hours: Math.floor(minutes / 60),
                  minutes: minutes % 60,
                }),
              ],
            ].map(([label, value]) => (
              <div className="flex justify-between gap-3" key={label}>
                <dt className="shrink-0 text-muted-foreground">{label}</dt>
                <dd className="text-right font-medium wrap-anywhere">
                  {value}
                </dd>
              </div>
            ))}
          </dl>
          <div className="grid grid-cols-2 gap-3">
            {data.schedules.map((slot, index) => {
              const grade = punchGrade(slot)
              const action =
                (slot.workMode === "OVERTIME" && mode !== "OVERTIME"
                  ? t("calendar.mode.OVERTIME") + " · "
                  : "") + t(slot.eventType === "CHECK_IN" ? "entry" : "leave")
              const time = slot.event
                ? clock.format(new Date(slot.event.time))
                : "—"
              return (
                <div
                  key={slot.scheduledTime + index}
                  className="grid min-w-0 content-start gap-1 border p-3 text-sm"
                >
                  <span className="text-muted-foreground">
                    {action} · {clock.format(new Date(slot.scheduledTime))}
                  </span>
                  <strong
                    className="text-xl tabular-nums"
                    style={{ color: grade.color }}
                  >
                    {time}
                  </strong>
                  {slot.workMode !== "OFFICE" && (
                    <figure className="my-1 aspect-video w-full bg-muted/40">
                      <PunchPhoto
                        key={slot.event?.photoUrl}
                        url={slot.event?.photoUrl}
                        label={action + " · " + time}
                        retry={() => refetch()}
                      />
                    </figure>
                  )}
                  <span style={{ color: grade.color }}>{t(grade.label)}</span>
                </div>
              )
            })}
          </div>
        </>
      ) : (
        <div
          role="status"
          className="grid justify-items-start gap-3 pt-5 text-sm text-muted-foreground"
        >
          {!error ? (
            t("loading")
          ) : code === "NON_WORKING_DAY" ? (
            t("calendar.off")
          ) : code === "ATTENDANCE_DAY_NOT_FOUND" ? (
            t("calendar.missing")
          ) : (
            <>
              {t("calendar.dayError")}
              <Button variant="outline" onClick={() => refetch()}>
                {t("retry")}
              </Button>
            </>
          )}
        </div>
      )}
    </aside>
  )
}
