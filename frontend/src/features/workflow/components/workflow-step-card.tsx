import { Trash2, ArrowUp, ArrowDown } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { Input } from "@/components/ui/input"
import {
  fromHours,
  toHours,
  type DurationUnit,
  type WorkflowStep,
} from "../api/workflow"

type Props = {
  step: WorkflowStep
  number: number
  onRemove: () => void
  onChange: (step: WorkflowStep) => void
  up?: () => void
  down?: () => void
}

export function WorkflowStepCard({
  step,
  number,
  onRemove,
  onChange,
  up,
  down,
}: Props) {
  const { t } = useTranslation("common", { keyPrefix: "manager.workflow" })
  const duration = step.stepType === "DURATION"
  const unit = step.durationUnit ?? "hours"
  const durationPattern =
    unit === "minutes"
      ? "[0-9]{1,10}([.,][0-9]{1,6})?"
      : unit === "days"
        ? "[0-9]{1,8}([.,][0-9]{1,9})?"
        : "[0-9]{1,8}([.,][0-9]{1,6})?"
  function validDuration(value: number) {
    const hours = toHours(value, unit)
    return hours < 100_000_000 && (value === 0 || hours > 0)
  }
  function changeUnit(next: DurationUnit) {
    const value = step.threshold
    if (value === "" || value == null) {
      onChange({ ...step, durationUnit: next })
      return
    }
    const amount = Number(String(value).replace(",", "."))
    if (!Number.isFinite(amount)) return
    if (!validDuration(amount)) return
    onChange({
      ...step,
      durationUnit: next,
      threshold: fromHours(toHours(amount, unit), next),
    })
  }
  return (
    <article className="grid gap-3 border bg-card p-4 text-sm">
      <div className="flex items-center gap-2">
        <h3 className="mr-auto font-semibold">
          {t("step", { number })} · {t(step.stepType)}
        </h3>
        {up && (
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="size-10"
            aria-label={t("up")}
            onClick={up}
          >
            <ArrowUp className="size-5" />
          </Button>
        )}
        {down && (
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="size-10"
            aria-label={t("down")}
            onClick={down}
          >
            <ArrowDown className="size-5" />
          </Button>
        )}
        <Button
          type="button"
          variant="ghost"
          size="icon"
          className="size-10"
          aria-label={t("remove", { number })}
          onClick={onRemove}
        >
          <Trash2 className="size-5" />
        </Button>
      </div>
      <div className="flex flex-wrap items-end gap-3">
        {step.stepType !== "LEVEL" && (
          <>
            <label className="grid gap-1">
              {t("operator")}
              <NativeSelect
                className="w-full [&_select]:h-10"
                value={step.compareOperator ?? ""}
                onChange={(e) =>
                  onChange({ ...step, compareOperator: e.target.value })
                }
              >
                {["<", "<=", "=", ">=", ">"].map((op) => (
                  <NativeSelectOption key={op} value={op}>
                    {op}
                  </NativeSelectOption>
                ))}
              </NativeSelect>
            </label>
            <label className="grid min-w-24 flex-1 gap-1">
              {t(duration ? "DURATION" : "times")}
              <Input
                type={duration ? "text" : "number"}
                className="h-10"
                inputMode={duration ? "decimal" : "numeric"}
                pattern={duration ? durationPattern : undefined}
                ref={(input) => {
                  if (!input) return
                  const amount = Number(
                    String(step.threshold).replace(",", ".")
                  )
                  const invalid =
                    duration &&
                    Number.isFinite(amount) &&
                    !validDuration(amount)
                  input.setCustomValidity(invalid ? t("durationRange") : "")
                }}
                min={duration ? undefined : 0}
                max={duration ? undefined : 99999999}
                required
                step={duration ? undefined : 1}
                value={step.threshold ?? ""}
                onChange={(e) =>
                  onChange({ ...step, threshold: e.target.value })
                }
              />
            </label>
            {duration && (
              <label className="grid min-w-24 flex-1 gap-1">
                {t("unit")}
                <NativeSelect
                  className="w-full [&_select]:h-10"
                  name="durationUnit"
                  value={unit}
                  onChange={(event) =>
                    changeUnit(event.target.value as DurationUnit)
                  }
                >
                  <NativeSelectOption value="minutes">
                    {t("minutes")}
                  </NativeSelectOption>
                  <NativeSelectOption value="hours">
                    {t("hours")}
                  </NativeSelectOption>
                  <NativeSelectOption value="days">
                    {t("days")}
                  </NativeSelectOption>
                </NativeSelect>
              </label>
            )}
          </>
        )}
        <label className="grid min-w-32 flex-1 gap-1">
          {t("approver")}
          <NativeSelect
            className="w-full [&_select]:h-10"
            value={step.approvalLevel}
            onChange={(e) =>
              onChange({ ...step, approvalLevel: Number(e.target.value) })
            }
          >
            {[1, 2].map((level) => (
              <NativeSelectOption key={level} value={level}>
                {t("level", { level })}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </label>
      </div>
    </article>
  )
}
