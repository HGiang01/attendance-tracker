import { useEffect, useRef } from "react"
import { useQuery } from "@tanstack/react-query"
import { useTranslation } from "react-i18next"
import { X } from "lucide-react"
import { Button } from "@/components/ui/button"
import { WorkflowEditor } from "@/features/workflow"
import type { Form } from "@/lib/form-categories"
import { api } from "@/lib/axios"
import { cn } from "@/lib/utils"

type Props = {
  item: Form
  mode: "details" | "workflow"
  onClose: () => void
}

export function FormPanel({ item, mode, onClose }: Props) {
  const dialog = useRef<HTMLDialogElement>(null)
  const { t } = useTranslation("common", { keyPrefix: "manager" })
  const editing = mode === "workflow"
  useEffect(() => {
    const element = dialog.current!
    element.showModal()
    return () => element.close()
  }, [])
  return (
    <dialog
      ref={dialog}
      onCancel={onClose}
      aria-labelledby="form-panel-title"
      className={cn(
        "fixed inset-0 m-auto max-h-[90dvh] w-[calc(100%-1.5rem)] overflow-y-auto border bg-background p-4 text-foreground shadow-lg backdrop:bg-foreground/30 sm:p-6",
        editing ? "max-w-6xl" : "max-w-md"
      )}
    >
      <header className="mb-4 flex items-start justify-between gap-3">
        <h2
          id="form-panel-title"
          className="text-lg font-semibold wrap-anywhere"
        >
          {editing ? t("catalog.setup") : t("catalog.details")}
          <span className="block text-sm font-normal text-muted-foreground">
            {item.name === item.subName
              ? item.name
              : item.name + " · " + item.subName}
          </span>
        </h2>
        <Button
          variant="ghost"
          size="icon"
          aria-label={t("catalog.close")}
          onClick={onClose}
        >
          <X />
        </Button>
      </header>
      {editing ? (
        <WorkflowEditor id={item.id} onSaved={onClose} />
      ) : (
        <FormDetails id={item.id} />
      )}
    </dialog>
  )
}

function FormDetails({ id }: { id: string }) {
  const { t } = useTranslation("common", { keyPrefix: "manager" })
  const { data, isError, refetch } = useQuery({
    queryKey: ["form", id],
    queryFn: async ({ signal }) =>
      (
        await api.get<Form & { workflowName: string | null }>("/forms/" + id, {
          signal,
        })
      ).data,
    gcTime: 0,
  })
  if (isError)
    return (
      <div role="alert">
        {t("catalog.loadError")}{" "}
        <Button variant="outline" onClick={() => void refetch()}>
          {t("catalog.retry")}
        </Button>
      </div>
    )
  if (!data) return <p role="status">{t("catalog.loading")}</p>
  return (
    <dl className="grid grid-cols-[auto_1fr] gap-3 text-sm wrap-anywhere [&>dt]:text-muted-foreground">
      <dt>{t("catalog.code")}</dt>
      <dd>{data.code}</dd>
      <dt>{t("catalog.name")}</dt>
      <dd>{data.name}</dd>
      <dt>{t("catalog.subName")}</dt>
      <dd>{data.subName}</dd>
      <dt>{t("workflow.name")}</dt>
      <dd>{data.workflowName || t("catalog.unconfigured")}</dd>
      <dt>{t("catalog.status")}</dt>
      <dd
        className={
          data.configured
            ? "text-emerald-600 dark:text-emerald-400"
            : "text-destructive"
        }
      >
        {t(data.configured ? "catalog.active" : "catalog.inactive")}
      </dd>
    </dl>
  )
}
