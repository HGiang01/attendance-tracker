import { isAxiosError } from "@/lib/axios"
import { useWorkingDays } from "@/lib/use-working-days"
import { useAttendanceSettings } from "@/lib/use-attendance-settings"
import { useEffect, useState } from "react"
import { useTranslation } from "react-i18next"
import {
  BriefcaseBusiness,
  Building2,
  Check,
  MapPin,
  MapPinCheck,
  LoaderCircle,
} from "lucide-react"
import { officeStatus } from "../office-status"
import { attendanceColors, punchGrade, timingGrade } from "../attendance-colors"
import { shiftPhase } from "../shift-phase"
import { DayOffMessage } from "./day-off-message"
import { PhotoAttendance } from "./photo-attendance"
import { OfficeBuilding } from "./office-building"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { useOfficeLocation } from "../hooks/use-office-location"
import { consentRequired, useOfficeDay } from "../api/use-office-day"
import {
  fresh,
  accuracyAllowed,
  locationAllowed,
  meters,
  officeConfig,
  type Point,
} from "../location"

const accuracyLimit = Number(import.meta.env.VITE_COMPANY_GPS_ACCURACY)
const timeZone = "Asia/Ho_Chi_Minh"
const dateKey = new Intl.DateTimeFormat("sv-SE", { timeZone })
const clock = new Intl.DateTimeFormat("en-GB", {
  timeZone,
  timeStyle: "medium",
})
const card = "border bg-card p-4 text-card-foreground sm:p-6"
const detailIcon = "size-6 shrink-0 text-sidebar-primary"

function coordinates(point: Point) {
  return point.latitude.toFixed(6) + ", " + point.longitude.toFixed(6)
}

export function OfficeAttendance({ userId }: { userId: string }) {
  const { t, i18n } = useTranslation("attendance")
  const { formatDays } = useWorkingDays()
  const [now, setNow] = useState(() => new Date())
  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 1000)
    return () => clearInterval(timer)
  }, [])
  const date = dateKey.format(now)
  const { day, recordAttendance } = useOfficeDay(userId, date)
  const settings = useAttendanceSettings()
  const data = day.data
  const location = useOfficeLocation(
    !!data && !day.isError,
    i18n.resolvedLanguage || "vi"
  )
  const { fix, error } = location
  const permission = (
    <div className="flex max-w-sm flex-col items-center gap-3 text-center text-sm text-muted-foreground">
      <p role="status" className="grid min-h-16 place-items-center">
        {t(error ?? (fix ? "stale" : "locating"))}
      </p>
      {location.canRequest && (
        <Button
          type="button"
          className="h-11 translate-y-0! transition-colors disabled:opacity-100"
          disabled={location.requesting}
          aria-busy={location.requesting}
          onClick={location.retry}
        >
          {location.requesting ? (
            <LoaderCircle className="animate-spin" />
          ) : (
            <MapPin />
          )}
          {t("requestLocation")}
        </Button>
      )}
    </div>
  )
  if (day.isPending || settings.isPending)
    return (
      <>
        <p role="status">{t("loading")}</p>
        {!fix && permission}
      </>
    )
  const errorCode = isAxiosError(day.error)
    ? day.error.response?.data?.errorCode
    : undefined
  if (errorCode === "NON_WORKING_DAY" || errorCode === "LEAVE_DAY")
    return <DayOffMessage date={now} leave={errorCode === "LEAVE_DAY"} />
  if (!data || data.date !== date || !settings.data)
    return (
      <section className={card}>
        <p role="alert">{t("loadError")}</p>
        <Button
          className="mt-3"
          onClick={() => {
            void day.refetch()
            void settings.refetch()
          }}
        >
          {t("retry")}
        </Button>
        {!fix && permission}
      </section>
    )

  const { officeRadiusMeters, punchWindowMinutes } = settings.data
  const office = officeConfig(
    officeRadiusMeters,
    import.meta.env.VITE_COMPANY_LAT,
    import.meta.env.VITE_COMPANY_LNG
  )
  const { activeScheduleIndex, punchTimes, canRecord, finished } = officeStatus(
    data.schedules,
    now,
    punchWindowMinutes
  )
  const punchMode = data.schedules[activeScheduleIndex].workMode
  const needsPhoto = punchMode !== "OFFICE"
  const phase = shiftPhase(
    data,
    clock.format(now),
    data.workMode,
    punchTimes,
    data.schedules.map((schedule) => schedule.status),
    punchWindowMinutes
  )
  const grades = data.schedules.map((slot, index) =>
    slot.workMode === "OVERTIME" || slot.expectedTime !== slot.scheduledTime
      ? slot.status === "WAITING"
        ? null
        : punchGrade(slot)
      : timingGrade(slot.eventType, phase.grades[index])
  )
  const badgeColor =
    punchMode === "OVERTIME"
      ? attendanceColors.overtimeHours
      : {
          beforeShift: undefined,
          earlyCheckIn: attendanceColors.earlyArrivalHours,
          checkInWindow: attendanceColors.regularHours,
          working: attendanceColors.regularHours,
          onBreak: attendanceColors.breakHours,
          endingSoon: attendanceColors.earlyDepartureHours,
          checkOutWindow: attendanceColors.regularHours,
          afterShift: undefined,
        }[phase.label]
  const mode =
    data.workMode === "FIELD"
      ? "field"
      : data.workMode === "BUSINESS_TRIP"
        ? "trip"
        : data.workMode === "OVERTIME"
          ? "calendar.mode.OVERTIME"
          : "office"
  // The GPS callback may run between clock ticks.
  const current =
    fix && fresh(fix.timestamp, Math.max(now.getTime(), fix.timestamp))
  const distance = !needsPhoto && office && fix ? meters(office, fix) : null
  const inside = current && locationAllowed(punchMode, fix, office)
  const accurate = fix && accuracyAllowed(fix.accuracy, accuracyLimit)
  const canPunch =
    inside && accurate && canRecord && !recordAttendance.isPending
  function submit(photo?: Blob) {
    const submittedAt = new Date()
    if (
      (needsPhoto && !photo) ||
      !canRecord ||
      !canPunch ||
      !fix ||
      !fresh(fix.timestamp, submittedAt.getTime()) ||
      dateKey.format(submittedAt) !== date
    )
      return
    recordAttendance.mutate(
      {
        latitude: fix.latitude,
        longitude: fix.longitude,
        photo,
      },
      {
        onSuccess: () => {
          recordAttendance.reset()
          if (photo) toast.success(t("photoSaved"))
        },
        onError: (error) =>
          toast.error(t(consentRequired(error) ? "consentRequired" : "failed")),
      }
    )
  }

  const header = (
    <section className={card}>
      <div className="flex items-center justify-between gap-2 border-b pb-2.5">
        <div className="flex min-w-0 items-center gap-3 text-xs font-semibold sm:text-sm">
          <BriefcaseBusiness className={detailIcon} />
          <span className="wrap-anywhere">
            {data.shift} ·{" "}
            <span className="whitespace-nowrap tabular-nums">
              {data.start.slice(0, 5)}–{data.end.slice(0, 5)}
            </span>
            <span className="block text-xs font-normal text-muted-foreground">
              {formatDays(data.workingDays)}
            </span>
          </span>
        </div>
        <span
          role="status"
          style={{ backgroundColor: badgeColor }}
          className={
            "max-w-[54%] rounded px-2 py-1.5 text-center text-xs font-semibold " +
            (badgeColor ? "text-black" : "bg-muted text-muted-foreground")
          }
        >
          {t(punchMode === "OVERTIME" ? "calendar.mode.OVERTIME" : phase.label)}
        </span>
      </div>
      {day.isError && <p role="alert">{t("loadError")}</p>}
      <div className="flex flex-wrap items-center justify-between gap-2 pt-2.5">
        <span
          title={data.project}
          className="flex items-center gap-3 text-xs font-semibold sm:text-sm"
        >
          <Building2 className={detailIcon} />
          {t(mode)}
        </span>
        <ol aria-label={t("history")} className="flex gap-1.5 sm:gap-3">
          {punchTimes.map((punchTime, scheduleIndex) => {
            const grade = grades[scheduleIndex]
            return (
              <li
                key={scheduleIndex}
                aria-label={
                  (data.schedules[scheduleIndex].workMode === "OVERTIME"
                    ? t("calendar.mode.OVERTIME") + " · "
                    : "") +
                  t(
                    data.schedules[scheduleIndex].eventType === "CHECK_IN"
                      ? "entry"
                      : "leave"
                  ) +
                  (grade ? " · " + t(grade.label) : "")
                }
                aria-current={
                  activeScheduleIndex === scheduleIndex ? "step" : undefined
                }
                className="flex flex-col items-center gap-1 font-mono text-[11px] sm:text-xs"
              >
                <span
                  className={
                    "grid h-6 w-8 place-items-center rounded-sm border font-bold sm:h-7 sm:w-10 " +
                    (punchTime
                      ? "border-primary bg-primary text-primary-foreground"
                      : "bg-transparent text-muted-foreground")
                  }
                >
                  {punchTime ? <Check className="size-5" /> : scheduleIndex + 1}
                </span>
                <span className="text-muted-foreground">
                  {punchTime?.slice(0, 5) ?? "--:--"}
                </span>
              </li>
            )
          })}
        </ol>
      </div>
    </section>
  )
  const details = (
    <div
      className={
        needsPhoto ? "flex flex-col gap-2" : "flex flex-col gap-2 border-t pt-3"
      }
    >
      <div className="flex flex-wrap items-baseline justify-between gap-1">
        <time className="font-mono text-2xl leading-none font-bold tabular-nums sm:text-4xl">
          {clock.format(now)}
        </time>
        <span className="text-xs text-muted-foreground first-letter:uppercase sm:text-sm">
          {now.toLocaleDateString(i18n.resolvedLanguage, {
            weekday: "long",
            day: "2-digit",
            month: "2-digit",
            year: "numeric",
            timeZone,
          })}
        </span>
      </div>
      {fix && current && (
        <>
          <div className="flex items-start gap-3 leading-6 font-medium">
            <MapPin className={detailIcon} />
            <p className="line-clamp-2 wrap-anywhere">
              {location.address || t(location.loading ? "search" : "unknown")}
            </p>
          </div>
          <div className="flex flex-wrap items-center justify-between gap-1 font-mono text-[11px] sm:text-xs">
            <span className="text-muted-foreground">{coordinates(fix)}</span>
            <span
              className="flex items-center gap-1.5 font-semibold"
              title={
                office && distance !== null
                  ? Math.round(distance) + " m / " + office.radius + " m"
                  : undefined
              }
            >
              <span
                className={
                  "size-2 rounded-full " +
                  (inside && accurate ? "bg-green-600" : "bg-orange-500")
                }
              />
              {t(needsPhoto ? "gpsReady" : inside ? "inside" : "outside")} • ±
              {Number(fix.accuracy.toFixed(2))} m
            </span>
          </div>
          <div className="flex flex-wrap justify-between gap-1 text-[11px] text-muted-foreground">
            {office && distance !== null && (
              <span>
                {Math.round(distance)} m / {office.radius} m
              </span>
            )}
            <a
              className="underline"
              href="https://www.openstreetmap.org/copyright"
              target="_blank"
              rel="noreferrer"
            >
              © OpenStreetMap contributors
            </a>
          </div>
          {!accurate && (
            <p
              role="status"
              className="text-xs font-medium text-orange-600 dark:text-orange-400"
            >
              {Number.isFinite(accuracyLimit) && accuracyLimit > 0
                ? t("weakGps", { limit: accuracyLimit })
                : t("accuracyConfig")}
            </p>
          )}
        </>
      )}
    </div>
  )

  if (needsPhoto) {
    return (
      <PhotoAttendance
        key={date + punchMode}
        header={header}
        details={details}
        permission={!current && permission}
        enabled={!!canPunch}
        pending={recordAttendance.isPending}
        finished={finished}
        index={activeScheduleIndex}
        submit={submit}
      />
    )
  }

  return (
    <>
      <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-y-auto text-sm lg:gap-5">
        {header}
        <section className={card + " flex flex-1 flex-col"}>
          <div className="flex min-h-36 flex-1 flex-col items-center justify-center gap-3 py-3">
            <div className="flex h-[clamp(5rem,17dvh,9rem)] justify-center">
              <OfficeBuilding inside={!!inside && !!accurate} />
            </div>
            {!office && <p role="alert">{t("config")}</p>}
            {current ? (
              <div className="flex items-center gap-2 rounded border bg-background px-2 py-1 font-mono text-[11px] text-muted-foreground sm:text-xs">
                <span className="size-2 shrink-0 rounded-full bg-green-600" />
                {t("live")}
              </div>
            ) : (
              permission
            )}
          </div>
          {details}
        </section>
      </div>
      <Button
        className="h-12 w-full shrink-0 text-base font-semibold"
        disabled={!canPunch}
        onClick={() => submit()}
      >
        {recordAttendance.isPending ? (
          <LoaderCircle className="size-6 animate-spin" />
        ) : finished ? (
          <Check className="size-6" />
        ) : (
          <MapPinCheck className="size-6" />
        )}
        {t("punch")}
      </Button>
    </>
  )
}
