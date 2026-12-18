import { useEffect, useState } from "react"
import { useTranslation } from "react-i18next"
import {
  BriefcaseBusiness,
  Building2,
  Check,
  ChevronDown,
  MapPin,
  MapPinCheck,
  LoaderCircle,
} from "lucide-react"
import { officeStatus } from "../office-status"
import { shiftPhase, type Timing } from "../shift-phase"
import { OfficeBuilding } from "./office-building"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { useOfficeLocation } from "../hooks/use-office-location"
import { useOfficeDay } from "../api/use-office-day"
import {
  fresh,
  accuracyAllowed,
  locationAllowed,
  meters,
  officeConfig,
  type Point,
} from "../location"

const accuracyLimit = Number(import.meta.env.VITE_COMPANY_GPS_ACCURACY)
const office = officeConfig(
  import.meta.env.VITE_COMPANY_LAT,
  import.meta.env.VITE_COMPANY_LNG,
  import.meta.env.VITE_COMPANY_BUFFER
)
const timeZone = "Asia/Ho_Chi_Minh"
const dateKey = new Intl.DateTimeFormat("sv-SE", { timeZone })
const clock = new Intl.DateTimeFormat("en-GB", {
  timeZone,
  timeStyle: "medium",
})
const gradeColors: Record<Timing, string> = {
  early: "bg-muted text-muted-foreground",
  onTime: "bg-green-700 text-white",
  late: "bg-orange-400 text-black",
  overdue: "bg-red-700 text-white",
}
const card =
  "rounded-lg border bg-card p-3 text-card-foreground shadow-sm sm:p-5"

function coordinates(point: Point) {
  return point.latitude.toFixed(6) + ", " + point.longitude.toFixed(6)
}

export function OfficeAttendance({ userId }: { userId: string }) {
  const { t, i18n } = useTranslation("attendance")
  const [showHistory, setShowHistory] = useState(false)
  const [now, setNow] = useState(() => new Date())
  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 1000)
    return () => clearInterval(timer)
  }, [])
  const date = dateKey.format(now)
  const { day, recordAttendance } = useOfficeDay(userId, date)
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
  if (day.isPending)
    return (
      <>
        <p role="status">{t("loading")}</p>
        {!fix && permission}
      </>
    )
  if (!data || data.date !== date)
    return (
      <section className={card}>
        <p role="alert">{t("loadError")}</p>
        <Button className="mt-3" onClick={() => day.refetch()}>
          {t("retry")}
        </Button>
        {!fix && permission}
      </section>
    )

  const { seq, slots } = officeStatus(data.events, data.workMode)
  const phase = shiftPhase(data, clock.format(now), data.workMode, slots)
  const mode =
    data.workMode === "FIELD"
      ? "field"
      : data.workMode === "BUSINESS_TRIP"
        ? "trip"
        : "office"
  // The GPS callback may run between clock ticks.
  const current =
    fix && fresh(fix.timestamp, Math.max(now.getTime(), fix.timestamp))
  const distance =
    mode === "office" && office && fix ? meters(office, fix) : null
  const inside = current && locationAllowed(data.workMode, fix, office)
  const accurate = fix && accuracyAllowed(fix.accuracy, accuracyLimit)
  const canPunch =
    inside && accurate && seq !== null && !recordAttendance.isPending
  function submit() {
    const submittedAt = new Date()
    if (
      seq === null ||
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
      },
      {
        onError: () => toast.error(t("failed")),
      }
    )
  }

  return (
    <>
      <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto text-sm sm:gap-4">
        <section className={card}>
          <div className="flex items-center justify-between gap-2 border-b pb-2.5">
            <div className="flex min-w-0 items-center gap-1.5 text-xs font-semibold sm:text-sm">
              <BriefcaseBusiness className="size-4 shrink-0 text-sidebar-primary" />
              <span className="wrap-anywhere">
                {data.shift} ·{" "}
                <span className="whitespace-nowrap tabular-nums">
                  {data.start.slice(0, 5)}–{data.end.slice(0, 5)}
                </span>
              </span>
            </div>
            <button
              type="button"
              aria-expanded={showHistory}
              aria-controls="attendance-history"
              title={t("history")}
              onClick={() => setShowHistory(!showHistory)}
              className={
                "flex max-w-[54%] cursor-pointer items-center gap-1 rounded px-2 py-1.5 text-xs font-semibold " +
                (phase.grade
                  ? gradeColors[phase.grade]
                  : "bg-muted text-muted-foreground")
              }
            >
              <span role="status" aria-live="polite">
                {t(phase.label)}
                {phase.grade && " · " + t(phase.grade)}
              </span>
              <ChevronDown
                className={"size-3 " + (showHistory ? "rotate-180" : "")}
              />
            </button>
          </div>
          <div
            id="attendance-history"
            hidden={!showHistory}
            className="border-b py-2 text-xs"
          >
            <strong>{t("history")}</strong>
            {day.isError && <p role="alert">{t("loadError")}</p>}
            {!data.events.length && (
              <p className="mt-1 text-muted-foreground">{t("empty")}</p>
            )}
            {data.events.map((event) => (
              <div key={event.seq} className="mt-1 flex justify-between">
                <span>
                  {event.seq}. {t(event.seq % 2 ? "entry" : "leave")}
                  {phase.grades[event.seq - 1] &&
                    " · " + t(phase.grades[event.seq - 1]!)}
                </span>
                <time className="font-mono">
                  {clock.format(new Date(event.time))}
                </time>
              </div>
            ))}
          </div>
          <div className="flex flex-wrap items-center justify-between gap-2 pt-2.5">
            <span
              title={data.project}
              className="flex items-center gap-1.5 rounded border bg-background px-2 py-1.5 text-xs font-semibold"
            >
              <Building2 className="size-4 text-sidebar-primary" />
              {t(mode)}
            </span>
            <ol aria-label={t("history")} className="flex gap-1.5 sm:gap-3">
              {slots.map((value, i) => {
                const grade = phase.grades[i]
                return (
                  <li
                    key={i}
                    aria-label={
                      t(i % 2 === 0 ? "entry" : "leave") +
                      (grade ? " · " + t(grade) : "")
                    }
                    aria-current={seq === i + 1 ? "step" : undefined}
                    className={
                      "flex flex-col items-center gap-1 font-mono text-[11px] sm:text-xs " +
                      (!value && !grade && seq !== i + 1 ? "opacity-40" : "")
                    }
                  >
                    <span
                      className={
                        "grid h-6 w-8 place-items-center rounded-sm border font-bold sm:h-7 sm:w-10 " +
                        (grade
                          ? "border-transparent " + gradeColors[grade]
                          : value
                            ? "bg-muted text-foreground"
                            : seq === i + 1
                              ? "bg-foreground text-background"
                              : "bg-background text-muted-foreground")
                      }
                    >
                      {value ? <Check className="size-4" /> : i + 1}
                    </span>
                    <span className="text-muted-foreground">
                      {value?.slice(0, 5) ?? "--:--"}
                    </span>
                  </li>
                )
              })}
            </ol>
          </div>
        </section>
        <section className={card + " flex flex-1 flex-col"}>
          <div className="flex min-h-36 flex-1 flex-col items-center justify-center gap-3 py-3">
            <div className="flex h-[clamp(5rem,17dvh,9rem)] justify-center">
              <OfficeBuilding inside={!!inside && !!accurate} />
            </div>
            {mode === "office" && !office && <p role="alert">{t("config")}</p>}
            {current ? (
              <div className="flex items-center gap-2 rounded border bg-background px-2 py-1 font-mono text-[11px] text-muted-foreground sm:text-xs">
                <span className="size-2 shrink-0 rounded-full bg-green-600" />
                {t("live")}
              </div>
            ) : (
              permission
            )}
          </div>
          <div className="space-y-2 border-t pt-3">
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
                <div className="flex items-start gap-1.5 font-medium">
                  <MapPin className="mt-0.5 size-4 shrink-0 text-sidebar-primary" />
                  <p className="wrap-anywhere">
                    {location.address ||
                      t(location.loading ? "search" : "unknown")}
                  </p>
                </div>
                <div className="flex flex-wrap items-center justify-between gap-1 font-mono text-[11px] sm:text-xs">
                  <span className="text-muted-foreground">
                    {coordinates(fix)}
                  </span>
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
                        (inside && accurate ? "bg-green-600" : "bg-destructive")
                      }
                    />
                    {t(
                      mode !== "office"
                        ? "gpsReady"
                        : inside
                          ? "inside"
                          : "outside"
                    )}{" "}
                    • ±{Number(fix.accuracy.toFixed(2))} m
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
                    className="text-xs font-medium text-destructive"
                  >
                    {Number.isFinite(accuracyLimit) && accuracyLimit > 0
                      ? t("weakGps", { limit: accuracyLimit })
                      : t("accuracyConfig")}
                  </p>
                )}
              </>
            )}
          </div>
        </section>
      </div>
      <Button
        className="h-12 w-full shrink-0 text-base font-semibold"
        disabled={!canPunch}
        onClick={submit}
      >
        {recordAttendance.isPending ? (
          <LoaderCircle className="animate-spin" />
        ) : seq === null ? (
          <Check />
        ) : (
          <MapPinCheck />
        )}
        {t("punch")}
      </Button>
    </>
  )
}
