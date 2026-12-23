import { Trash2, ArrowUp, ArrowDown } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { Input } from "@/components/ui/input"
import type { WorkflowStep } from "../api/workflow"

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
  const unit = step.stepType === "COUNT" ? "times" : "hours"
  return (
    <article className="grid gap-3 border bg-card p-4 text-sm">
      <div className="flex items-center gap-1">
        <h3 className="mr-auto font-semibold">
          {t("step", { number })} · {t(step.stepType)}
        </h3>
        {up && (
          <Button
            type="button"
            variant="ghost"
            size="icon"
            aria-label={t("up")}
            onClick={up}
          >
            <ArrowUp />
          </Button>
        )}
        {down && (
          <Button
            type="button"
            variant="ghost"
            size="icon"
            aria-label={t("down")}
            onClick={down}
          >
            <ArrowDown />
          </Button>
        )}
        <Button
          type="button"
          variant="ghost"
          size="icon"
          aria-label={t("remove", { number })}
          onClick={onRemove}
        >
          <Trash2 />
        </Button>
      </div>
      <div className="flex flex-wrap items-end gap-3">
        {step.stepType !== "LEVEL" && (
          <>
            <label className="grid gap-1">
              {t("operator")}
              <NativeSelect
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
              {t(unit)}
              <Input
                type="number"
                min="0"
                max="99999999"
                required
                step={unit === "times" ? 1 : 0.000001}
                value={step.threshold ?? ""}
                onChange={(e) =>
                  onChange({ ...step, threshold: e.target.value })
                }
              />
            </label>
          </>
        )}
        <label className="grid flex-1 gap-1">
          {t("approver")}
          <NativeSelect
            className="w-full"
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
