import { useState, type SubmitEvent } from "react"
import { Clock, MapPin, Timer } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import { toast } from "@/components/ui/sonner"
import {
  useAttendanceSettings,
  type AttendanceSettings,
} from "@/lib/use-attendance-settings"
import { adminErrorKey } from "../admin-error"
import { useUpdateSettings } from "../api/settings"
import { LoadState } from "./load-state"

// The backend and the database check the same limits.
const fields = [
  { key: "officeRadiusMeters", icon: MapPin, min: 5, max: 1000 },
  { key: "graceWindowMinutes", icon: Timer, min: 0, max: 120 },
  { key: "punchWindowMinutes", icon: Clock, min: 1, max: 60 },
] as const

/** Writes minutes after midnight as 07:30. */
function clock(minutes: number) {
  return [Math.floor(minutes / 60), minutes % 60]
    .map((part) => String(part).padStart(2, "0"))
    .join(":")
}

export function SettingsForm() {
  const settings = useAttendanceSettings()

  if (!settings.data)
    return (
      <LoadState
        failed={settings.isError}
        onRetry={() => void settings.refetch()}
      />
    )

  return <SettingsFields saved={settings.data} />
}

function SettingsFields({ saved }: { saved: AttendanceSettings }) {
  const { t } = useTranslation("admin")
  const update = useUpdateSettings()
  const [values, setValues] = useState({
    officeRadiusMeters: String(saved.officeRadiusMeters),
    graceWindowMinutes: String(saved.graceWindowMinutes),
    punchWindowMinutes: String(saved.punchWindowMinutes),
  })
  const radius = Number(values.officeRadiusMeters)
  const grace = Number(values.graceWindowMinutes)
  const punch = Number(values.punchWindowMinutes)
  // The examples use a shift starting at 08:00 and a work day of 8 hours.
  const start = 8 * 60
  const examples = {
    officeRadiusMeters: t("settings.examples.officeRadiusMeters", { radius }),
    graceWindowMinutes: t("settings.examples.graceWindowMinutes", {
      hours: Math.floor((start - grace) / 60),
      minutes: (start - grace) % 60,
    }),
    punchWindowMinutes: t("settings.examples.punchWindowMinutes", {
      from: clock(start - punch),
      to: clock(start + punch),
    }),
  }

  function save(event: SubmitEvent) {
    event.preventDefault()
    update.mutate(
      {
        officeRadiusMeters: radius,
        graceWindowMinutes: grace,
        punchWindowMinutes: punch,
      },
      {
        onSuccess: () => toast.success(t("settings.saved")),
        onError: (error) => toast.error(t(adminErrorKey(error))),
      }
    )
  }

  return (
    <form onSubmit={save} className="flex flex-1 flex-col gap-3 sm:gap-5">
      <div className="grid flex-1 auto-rows-fr gap-3 sm:gap-5">
        {fields.map(({ key, icon: Icon, min, max }) => (
          <div
            key={key}
            className="grid content-center items-center gap-3 border bg-card p-4 sm:p-6 lg:grid-cols-[1fr_1fr_14rem] lg:gap-8"
          >
            <div className="flex items-center gap-4">
              <span className="grid size-11 shrink-0 place-items-center bg-primary text-primary-foreground">
                <Icon aria-hidden className="size-5" />
              </span>
              <div className="grid gap-1">
                <Label htmlFor={key} className="text-base font-semibold">
                  {t(`fields.${key}`)}
                </Label>
                <p id={key + "-hint"} className="text-sm text-muted-foreground">
                  {t(`settings.${key}`)} {t("settings.limits", { min, max })}
                </p>
              </div>
            </div>
            <p className="text-sm max-lg:order-last">
              {values[key] !== "" &&
                Number(values[key]) >= min &&
                Number(values[key]) <= max &&
                examples[key]}
            </p>
            <Input
              id={key}
              type="number"
              inputMode="numeric"
              className="h-10"
              required
              min={min}
              max={max}
              step={1}
              value={values[key]}
              onChange={(event) =>
                setValues({ ...values, [key]: event.target.value })
              }
              aria-describedby={key + "-hint"}
            />
          </div>
        ))}
      </div>
      <div className="grid gap-3 lg:flex lg:items-center lg:justify-between">
        <p className="text-sm text-muted-foreground">{t("settings.hint")}</p>
        <Button
          type="submit"
          className="h-10 lg:min-w-40"
          disabled={update.isPending}
        >
          {t("save")}
        </Button>
      </div>
    </form>
  )
}
