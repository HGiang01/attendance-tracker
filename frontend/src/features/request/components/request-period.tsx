import { useTranslation } from "react-i18next"
import { Field, FieldLabel } from "@/components/ui/field"
import { Input } from "@/components/ui/input"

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
  function field(key: keyof RequestPeriod, label: string) {
    return (
      <Field className="min-w-0">
        <FieldLabel htmlFor={key}>{label}</FieldLabel>
        <Input
          id={key}
          name={key}
          type={key.endsWith("Date") ? "date" : "time"}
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

  return (
    <div className="grid min-w-0 grid-cols-2 gap-3">
      {multiDay ? (
        <>
          {field("startDate", t("from"))}
          {field("endDate", t("to"))}
        </>
      ) : (
        <div className="col-span-2">{field("startDate", t("date"))}</div>
      )}
      {field("startTime", t("fromTime"))}
      {field("endTime", t("toTime"))}
      <p className="col-span-2 text-xs text-muted-foreground">{t("time")}</p>
    </div>
  )
}
