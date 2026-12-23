import type { Form } from "@/lib/form-categories"
import { useState } from "react"
import { useQuery, useQueryClient } from "@tanstack/react-query"
import { useTranslation } from "react-i18next"
import { Plus, Save } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { toast } from "@/components/ui/sonner"

import {
  workflowConfig,
  type WorkflowConfig,
  type WorkflowStep,
} from "../api/workflow"
import { WorkflowStepCard } from "./workflow-step-card"

type Props = {
  forms: Form[]
  loadFailed: boolean
  initialFormId: string | null
}

export function WorkflowEditor({ forms, loadFailed, initialFormId }: Props) {
  const { t } = useTranslation("common", { keyPrefix: "manager.workflow" })
  const [selected, setSelected] = useState("")
  const [drafts, setDrafts] = useState<Record<string, WorkflowConfig>>({})
  const [saving, setSaving] = useState(false)
  const id =
    selected ||
    forms.find((form) => form.id === initialFormId)?.id ||
    forms[0]?.id ||
    ""
  const key = ["workflow", id]
  const client = useQueryClient()
  const query = useQuery({
    queryKey: key,
    queryFn: () => workflowConfig(id),
    enabled: !!id,
  })
  const config = drafts[id] ?? query.data
  const rules = config?.rules ?? []
  function change(patch: Partial<WorkflowConfig>) {
    if (config) setDrafts({ ...drafts, [id]: { ...config, ...patch } })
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
  if (query.isError || loadFailed) return <p role="alert">{t("loadFailed")}</p>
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
          const rest = { ...drafts }
          delete rest[id]
          setDrafts(rest)
          toast.success(t("saved"))
        } catch {
          toast.error(t("failed"))
        } finally {
          setSaving(false)
        }
      }}
    >
      <aside className="grid min-w-0 gap-4 border bg-card p-4 text-sm">
        <label className="grid gap-2 font-medium">
          {t("type")}
          <NativeSelect
            disabled={saving}
            className="w-full min-w-0"
            value={id}
            onChange={(e) => setSelected(e.target.value)}
          >
            {forms.map((item) => (
              <NativeSelectOption key={item.id} value={item.id}>
                {item.name}
                {item.name !== item.subName ? " · " + item.subName : ""}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </label>
        <label className="grid gap-2 font-medium">
          {t("name")}
          <Input
            value={config?.name ?? ""}
            disabled={!config || saving}
            required
            maxLength={255}
            onChange={(e) => change({ name: e.target.value })}
          />
        </label>
        <p className="leading-relaxed text-muted-foreground">{t("routing")}</p>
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
        <div className="flex flex-wrap gap-2">
          {(["DURATION", "COUNT", "LEVEL"] as const).map((kind) => (
            <Button
              type="button"
              key={kind}
              disabled={
                kind === "LEVEL" && rules.some((s) => s.stepType === "LEVEL")
              }
              variant="outline"
              onClick={() => add(kind)}
            >
              <Plus />
              {t(kind)}
            </Button>
          ))}
        </div>
        <footer className="sticky bottom-0 bg-background py-3">
          <Button type="submit" className="w-full" disabled={!rules.length}>
            <Save />
            {t("save")}
          </Button>
        </footer>
      </fieldset>
    </form>
  )
}
