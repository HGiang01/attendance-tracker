import { useTranslation } from "react-i18next"
import { Field, FieldLabel } from "@/components/ui/field"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"

const range = (length: number) =>
  Array.from({ length }, (_, value) => String(value).padStart(2, "0"))
const hours = range(24)
const minutes = range(60)

export type RequestPeriod = {
  startDate: string
  endDate: string
  startTime: string
  endTime: string
}

export function RequestPeriodFields({
  period,
  multiDay,
  onChange,
}: {
  period: RequestPeriod
  multiDay: boolean
  onChange: (period: RequestPeriod) => void
}) {
  const { t } = useTranslation("common", { keyPrefix: "submission" })
  function dateField(key: "startDate" | "endDate", label: string) {
    return (
      <Field className="min-w-0">
        <FieldLabel htmlFor={key}>{label}</FieldLabel>
        <Input
          id={key}
          name={key}
          type="date"
          className="h-10 w-full min-w-0 px-2"
          required
          min={key === "endDate" ? period.startDate : undefined}
          value={period[key]}
          onChange={(event) =>
            onChange({ ...period, [key]: event.target.value })
          }
        />
      </Field>
    )
  }

  // Native time inputs follow the device's 12-hour setting.
  function timeField(key: "startTime" | "endTime", label: string) {
    const [hour = "", minute = ""] = period[key].split(":")
    const select = (id: string, options: string[], value: string) => (
      <NativeSelect
        id={id}
        className="w-full min-w-0 tabular-nums [&_select]:h-10"
        aria-label={`${label} · ${t(options === hours ? "hour" : "minute")}`}
        required
        disabled={options === minutes && !hour}
        value={value}
        onChange={(event) =>
          onChange({
            ...period,
            [key]:
              options === hours
                ? `${event.target.value}:${minute || "00"}`
                : `${hour}:${event.target.value}`,
          })
        }
      >
        <NativeSelectOption value="" disabled>
          --
        </NativeSelectOption>
        {options.map((option) => (
          <NativeSelectOption key={option} value={option}>
            {option}
          </NativeSelectOption>
        ))}
      </NativeSelect>
    )
    return (
      <Field className="min-w-0">
        <FieldLabel htmlFor={key}>{label}</FieldLabel>
        <div className="grid grid-cols-[1fr_auto_1fr] items-center gap-1.5">
          {select(key, hours, hour)}
          <span aria-hidden>:</span>
          {select(`${key}-minute`, minutes, minute)}
        </div>
      </Field>
    )
  }

  return (
    <div className="grid min-w-0 grid-cols-2 gap-3">
      {multiDay ? (
        <>
          {dateField("startDate", t("from"))}
          {dateField("endDate", t("to"))}
        </>
      ) : (
        <div className="col-span-2">{dateField("startDate", t("date"))}</div>
      )}
      {!multiDay && (
        <>
          {timeField("startTime", t("fromTime"))}
          {timeField("endTime", t("toTime"))}
          <p className="col-span-2 text-xs text-muted-foreground">
            {t("time")}
          </p>
        </>
      )}
    </div>
  )
}
