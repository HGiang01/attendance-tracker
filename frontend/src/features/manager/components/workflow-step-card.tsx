import { Trash2 } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import {
  approvers,
  operators,
  ruleUnit,
  type WorkflowStep,
  type WorkflowType,
} from "../workflow-preview"

type Props = {
  type: WorkflowType
  step: WorkflowStep
  number: number
  onChange: (step: WorkflowStep) => void
  onRemove?: () => void
}

export function WorkflowStepCard({
  type,
  step,
  number,
  onChange,
  onRemove,
}: Props) {
  const { t } = useTranslation("common", { keyPrefix: "manager.workflow" })
  const title = t("step", { number })
  const unit = ruleUnit(type, step)
  const metric =
    step.ruleType === "count"
      ? t("metric.lateEarly")
      : type.key === "lateEarly"
        ? t("metric.minutes")
        : t(`metric.${type.key}`)
  const selectClass =
    "w-full min-w-0 [&_select]:h-10 [&_select]:bg-muted [&_select]:truncate"
  return (
    <article
      aria-label={title}
      className="grid min-w-0 scroll-mt-20 gap-3 border bg-card p-3 text-sm text-card-foreground sm:p-4"
    >
      <div className="flex items-center justify-between border-b pb-2">
        <div className="flex flex-wrap items-center gap-2">
          <h3 className="text-base font-bold">{title}</h3>
          <span className="bg-muted px-2 py-1 text-xs font-medium text-muted-foreground">
            {t(step.ruleType)}
          </span>
        </div>
        <Button
          type="button"
          size="icon"
          variant="secondary"
          aria-label={t("remove", { number })}
          className="text-muted-foreground hover:text-destructive"
          disabled={!onRemove}
          onClick={onRemove}
        >
          <Trash2 aria-hidden />
        </Button>
      </div>
      <fieldset className="min-w-0">
        <legend className="mb-1.5 font-medium">{metric}</legend>
        <div className="grid grid-cols-[minmax(0,1.5fr)_minmax(6rem,1fr)] gap-2 sm:gap-3">
          <NativeSelect
            className={selectClass}
            aria-label={t("operator")}
            value={step.operator}
            onChange={(e) =>
              onChange({
                ...step,
                operator: e.target.value as WorkflowStep["operator"],
              })
            }
          >
            {Object.entries(operators).map(([key, symbol]) => (
              <NativeSelectOption key={key} value={key}>
                {symbol} {t(`operators.${key as keyof typeof operators}`)}
              </NativeSelectOption>
            ))}
          </NativeSelect>
          <label className="relative">
            <Input
              className="h-10 bg-muted pr-12 tabular-nums"
              aria-label={metric}
              type="number"
              required
              min="0"
              step={unit === "times" ? 1 : "any"}
              value={step.value}
              onChange={(e) => onChange({ ...step, value: e.target.value })}
            />
            <span className="pointer-events-none absolute inset-y-0 right-3 flex items-center text-xs text-muted-foreground">
              {t(unit)}
            </span>
          </label>
        </div>
      </fieldset>
      <label className="grid min-w-0 gap-1.5 border-t pt-3 font-medium">
        {t("approver")}
        <NativeSelect
          className={selectClass}
          value={step.approver}
          onChange={(e) =>
            onChange({
              ...step,
              approver: e.target.value as WorkflowStep["approver"],
            })
          }
        >
          {approvers.map((key) => (
            <NativeSelectOption key={key} value={key}>
              {t(`roles.${key}`)}
            </NativeSelectOption>
          ))}
        </NativeSelect>
      </label>
    </article>
  )
}
