import { useState } from "react"
import { useQuery, useQueryClient } from "@tanstack/react-query"
import { Trans, useTranslation } from "react-i18next"
import { Plus, Save, TriangleAlert } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { toast } from "@/components/ui/sonner"

import {
  workflowConfig,
  type WorkflowConfig,
  type WorkflowStep,
} from "../api/workflow"
import { WorkflowSummary } from "./workflow-summary"
import { WorkflowStepCard } from "./workflow-step-card"

type Props = { id: string; onSaved: () => void }

export function WorkflowEditor({ id, onSaved }: Props) {
  const { t } = useTranslation("common", { keyPrefix: "manager.workflow" })
  const [draft, setDraft] = useState<WorkflowConfig>()
  const [saving, setSaving] = useState(false)
  const key = ["workflow", id]
  const client = useQueryClient()
  const query = useQuery({
    queryKey: key,
    queryFn: () => workflowConfig(id),
    enabled: !!id,
  })
  const config = draft ?? query.data
  const rules = config?.rules ?? []
  function change(patch: Partial<WorkflowConfig>) {
    if (config) setDraft({ ...config, ...patch })
  }
  function move(i: number, delta: number) {
    const next = [...rules]
    next.splice(i + delta, 0, ...next.splice(i, 1))
    change({ rules: next })
  }
  function add(stepType: WorkflowStep["stepType"]) {
    const next = [...rules]
    const level = stepType === "LEVEL"
    const index = rules.findIndex((s) => s.stepType === "LEVEL")
    next.splice(index < 0 ? rules.length : index, 0, {
      stepType,
      threshold: level ? null : 1,
      compareOperator: level ? null : ">",
      approvalLevel: 1,
    })
    change({ rules: next })
  }
  if (query.isError) return <p role="alert">{t("loadFailed")}</p>
  return (
    <form
      className="mx-auto grid w-full max-w-6xl gap-5 lg:grid-cols-[2fr_3fr] lg:items-start"
      onSubmit={async (e) => {
        e.preventDefault()
        if (!config || saving || !rules.length) return
        setSaving(true)
        try {
          const saved = await workflowConfig(id, config)
          client.setQueryData(key, saved)
          void client.invalidateQueries({ queryKey: ["forms"] })
          void client.invalidateQueries({ queryKey: ["form", id] })
          onSaved()
          toast.success(t("saved"))
        } catch {
          toast.error(t("failed"))
        } finally {
          setSaving(false)
        }
      }}
    >
      <aside className="grid min-w-0 gap-3">
        <label htmlFor="workflow-name" className="font-semibold">
          {t("name")}
        </label>
        <div className="grid gap-4 border bg-card p-4 text-sm">
          <Input
            id="workflow-name"
            className="h-10"
            value={config?.name ?? ""}
            disabled={!config || saving}
            required
            maxLength={255}
            onChange={(e) => change({ name: e.target.value })}
          />
          <div
            id="workflow-routing"
            role="note"
            className="flex items-start gap-2.5 border-l-2 border-primary bg-muted/60 p-3 leading-relaxed"
          >
            <TriangleAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
            <p>
              <Trans
                ns="common"
                i18nKey="manager.workflow.routing"
                components={{ emphasis: <strong className="font-bold" /> }}
              />
            </p>
          </div>
        </div>
        {config && <WorkflowSummary rules={rules} />}
      </aside>
      <fieldset disabled={!config || saving} className="grid min-w-0 gap-3">
        <h2 className="font-semibold">
          {t("steps")} ({rules.length})
        </h2>
        {rules.map((step, i) => (
          <WorkflowStepCard
            key={i}
            step={step}
            number={i + 1}
            up={
              i > 0 && step.stepType !== "LEVEL" ? () => move(i, -1) : undefined
            }
            down={
              i + 1 < rules.length && rules[i + 1].stepType !== "LEVEL"
                ? () => move(i, 1)
                : undefined
            }
            onRemove={() => change({ rules: rules.filter((_, j) => i !== j) })}
            onChange={(next) =>
              change({ rules: rules.map((s, j) => (i === j ? next : s)) })
            }
          />
        ))}
        <div className="grid gap-2 sm:grid-cols-3">
          {(["DURATION", "COUNT", "LEVEL"] as const).map((kind) => (
            <Button
              type="button"
              key={kind}
              className="h-10 w-full"
              disabled={
                kind === "LEVEL" && rules.some((s) => s.stepType === "LEVEL")
              }
              variant="outline"
              onClick={() => add(kind)}
            >
              <Plus className="size-5" />
              {t(kind)}
            </Button>
          ))}
        </div>
      </fieldset>
      <footer className="flex justify-end border-t pt-4 lg:col-span-2">
        <Button
          type="submit"
          className="h-10 w-full px-4 sm:w-auto"
          disabled={!config || saving || !rules.length}
        >
          <Save className="size-5" />
          {t("save")}
        </Button>
      </footer>
    </form>
  )
}
