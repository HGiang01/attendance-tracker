import { useRef, useState } from "react"
import { Clock3, Hash, Plus, Save } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { toast } from "@/components/ui/sonner"
import {
  defaultStep,
  loadPreview,
  operators,
  ruleUnit,
  workflowTypes,
  type WorkflowStep,
  type WorkflowType,
} from "../workflow-preview"
import { WorkflowStepCard } from "./workflow-step-card"

type Reason = WorkflowType["reasons"][number]

export function WorkflowEditor() {
  const { t } = useTranslation("common")
  const w = useTranslation("common", { keyPrefix: "manager.workflow" }).t
  const [type, setType] = useState<WorkflowType>(workflowTypes[0])
  const [reason, setReason] = useState<Reason>(type.reasons[0])
  const [drafts, setDrafts] = useState<Record<string, WorkflowStep[]>>(() => ({
    [reason]: loadPreview(reason),
  }))
  const steps = drafts[reason]
  const list = useRef<HTMLDivElement>(null)
  const dialog = useRef<HTMLDialogElement>(null)

  function selectReason(key: Reason) {
    setReason(key)
    if (!drafts[key]) setDrafts({ ...drafts, [key]: loadPreview(key) })
  }

  function update(next: WorkflowStep[]) {
    setDrafts({ ...drafts, [reason]: next })
  }

  function addStep(ruleType: WorkflowStep["ruleType"]) {
    const next: WorkflowStep =
      ruleType === "time"
        ? { ruleType, operator: "gt", value: "2", approver: "deputy" }
        : { ruleType, operator: "gt", value: "3", approver: "chairman" }
    update([...steps, next])
    requestAnimationFrame(() =>
      list.current?.lastElementChild?.scrollIntoView({ block: "center" })
    )
  }

  return (
    <form
      className="mx-auto grid w-full max-w-6xl min-w-0 gap-4 lg:grid-cols-[minmax(20rem,2fr)_3fr] lg:items-start lg:gap-6"
      onSubmit={(event) => {
        event.preventDefault()
        try {
          sessionStorage.setItem(
            "workflow-preview:" + reason,
            JSON.stringify(steps)
          )
          toast.success(w("saved"))
        } catch {
          toast.error(w("failed"))
        }
      }}
    >
      <aside className="grid min-w-0 gap-4 lg:sticky lg:top-20">
        <section className="grid min-w-0 gap-3 border bg-card p-3 text-sm text-card-foreground sm:gap-4 sm:p-5">
          <div className="flex flex-wrap items-start justify-between gap-2">
            <div>
              <h2 className="text-base font-bold">{w("scope")}</h2>
              <p className="mt-0.5 text-xs text-muted-foreground">
                {w("editing", { count: steps.length })}
              </p>
            </div>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => dialog.current?.showModal()}
            >
              <Plus aria-hidden />
              {w("new")}
            </Button>
          </div>
          <label className="grid min-w-0 gap-1.5 font-medium">
            {w("type")}
            <NativeSelect
              className="w-full min-w-0 [&_select]:h-10 [&_select]:truncate [&_select]:bg-muted"
              value={type.key}
              onChange={(event) => {
                const next = workflowTypes.find(
                  (item) => item.key === event.target.value
                )
                if (next) {
                  setType(next)
                  selectReason(next.reasons[0])
                }
              }}
            >
              {workflowTypes.map((item) => (
                <NativeSelectOption value={item.key} key={item.key}>
                  {t(`manager.inbox.${item.key}`)}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          </label>
          <label className="grid min-w-0 gap-1.5 font-medium">
            {w("reason")}
            <NativeSelect
              className="w-full min-w-0 [&_select]:h-10 [&_select]:truncate [&_select]:bg-muted"
              value={reason}
              onChange={(event) => selectReason(event.target.value as Reason)}
            >
              {type.reasons.map((key) => (
                <NativeSelectOption key={key} value={key}>
                  {w(`reasons.${key}`)}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          </label>
        </section>
        <section className="hidden border bg-card p-5 text-card-foreground lg:block">
          <h2 className="font-semibold">{w("summary")}</h2>
          <ol className="mt-3 max-h-[32dvh] divide-y overflow-auto text-sm">
            {steps.map((step, index) => (
              <li
                key={index}
                className="flex items-center justify-between gap-2 py-3"
              >
                <span className="shrink-0 text-muted-foreground tabular-nums">
                  {operators[step.operator]} {step.value || "…"}{" "}
                  {w(ruleUnit(type, step))}
                </span>
                <span className="text-right font-medium">
                  {w(`roles.${step.approver}`)}
                </span>
              </li>
            ))}
          </ol>
        </section>
      </aside>
      <section className="grid min-w-0 gap-3 sm:gap-4">
        <div className="flex items-center justify-between">
          <h2 className="font-semibold">{w("steps")}</h2>
          <span className="bg-muted px-2 py-1 font-mono text-sm font-semibold">
            {w("countLabel", {
              number: String(steps.length).padStart(2, "0"),
              count: steps.length,
            })}
          </span>
        </div>
        <div ref={list} className="grid min-w-0 gap-3 sm:gap-4">
          {steps.map((step, index) => (
            <WorkflowStepCard
              key={index}
              type={type}
              number={index + 1}
              step={step}
              onChange={(next) =>
                update(steps.map((item, i) => (i === index ? next : item)))
              }
              onRemove={
                steps.length > 1
                  ? () => update(steps.filter((_, i) => i !== index))
                  : undefined
              }
            />
          ))}
        </div>
        <div className="grid grid-cols-2 gap-2 sm:gap-3">
          {(["time", "count"] as const).map((rule) => {
            const Icon = rule === "time" ? Clock3 : Hash
            return (
              <Button
                key={rule}
                type="button"
                variant="outline"
                className="h-auto min-h-11 gap-1.5 border-dashed px-1 text-xs whitespace-normal sm:text-sm"
                onClick={() => addStep(rule)}
              >
                <Icon className="text-sidebar-primary" aria-hidden />
                {w(rule)}
              </Button>
            )
          })}
        </div>
        <footer className="sticky bottom-0 z-10 border-t bg-background pt-3 pb-[max(0.75rem,env(safe-area-inset-bottom))]">
          <Button className="h-12 w-full text-base font-semibold" type="submit">
            <Save aria-hidden />
            {w("save")}
          </Button>
        </footer>
      </section>
      <dialog
        ref={dialog}
        aria-labelledby="new-workflow"
        className="fixed inset-0 m-auto w-[calc(100%-2rem)] max-w-sm border bg-card p-5 text-card-foreground backdrop:bg-black/60"
      >
        <h2 id="new-workflow" className="text-lg font-semibold">
          {w("new")}
        </h2>
        <p className="my-4 text-sm">
          {w("replace", { reason: w(`reasons.${reason}`) })}
        </p>
        <div className="grid grid-cols-2 gap-2">
          <Button
            type="button"
            variant="outline"
            className="h-10"
            onClick={() => dialog.current?.close()}
          >
            {w("cancel")}
          </Button>
          <Button
            type="button"
            className="h-10"
            onClick={() => {
              update([defaultStep(type.unit === "times" ? "count" : "time")])
              dialog.current?.close()
            }}
          >
            {w("create")}
          </Button>
        </div>
      </dialog>
    </form>
  )
}
