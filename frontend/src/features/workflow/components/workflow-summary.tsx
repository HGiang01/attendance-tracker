import { useTranslation } from "react-i18next"
import type { WorkflowStep } from "../api/workflow"

export function WorkflowSummary({ rules }: { rules: WorkflowStep[] }) {
  const { t, i18n } = useTranslation("common", {
    keyPrefix: "manager.workflow",
  })
  const number = new Intl.NumberFormat(i18n.language, {
    maximumFractionDigits: 9,
  })

  function threshold(step: WorkflowStep) {
    if (step.stepType === "LEVEL") {
      return t(rules.length === 1 ? "allRequests" : "remaining")
    }
    const value = Number(String(step.threshold).replace(",", "."))
    if (
      step.threshold == null ||
      step.threshold === "" ||
      !Number.isFinite(value)
    ) {
      return t("missingThreshold")
    }
    const operator = step.compareOperator?.replace(">=", "≥").replace("<=", "≤")
    const condition = `${operator} ${number.format(value)}`
    if (step.stepType === "COUNT") return condition
    const unit = step.durationUnit ?? "hours"
    return `${condition} ${t(`units.${unit}`, { count: value })}`
  }

  return (
    <section
      className="grid min-w-0 gap-3 border bg-card p-4 text-sm"
      aria-labelledby="workflow-summary"
    >
      <h3 id="workflow-summary" className="font-semibold">
        {t("summary")}
      </h3>
      {rules.length === 0 ? (
        <p className="text-muted-foreground">{t("emptySummary")}</p>
      ) : (
        <ol className="list-none divide-y border-t">
          {rules.map((step, index) => (
            <li
              key={index}
              className="flex items-center justify-between gap-3 py-3 last:pb-0"
            >
              <div className="min-w-0 leading-6 wrap-anywhere">
                {step.stepType === "LEVEL" ? (
                  threshold(step)
                ) : (
                  <>
                    {t(step.stepType)}{" "}
                    <strong className="inline-block font-semibold tabular-nums">
                      {threshold(step)}
                    </strong>
                  </>
                )}
              </div>
              <span className="shrink-0 bg-primary/10 px-2 py-1 font-semibold text-foreground">
                {t("level", { level: step.approvalLevel })}
              </span>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
