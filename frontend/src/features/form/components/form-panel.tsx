import { useEffect, useRef } from "react"
import { useTranslation } from "react-i18next"
import { X } from "lucide-react"
import { Button } from "@/components/ui/button"
import { WorkflowEditor } from "@/features/workflow"
import { formTypeKey, type Form } from "@/lib/form-categories"
import { useFormDetails } from "../api/get-forms"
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
        editing ? "max-w-6xl" : "max-w-lg"
      )}
    >
      <header className="mb-4 flex items-start justify-between gap-3">
        <h2
          id="form-panel-title"
          className="text-lg font-semibold wrap-anywhere"
        >
          {editing ? t("catalog.setup") : t("catalog.details")}
          <span className="block text-sm font-normal text-muted-foreground">
            {item.name}
          </span>
        </h2>
        <Button
          variant="ghost"
          size="icon"
          className="size-10"
          aria-label={t("catalog.close")}
          onClick={onClose}
        >
          <X className="size-5" />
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
  const { data, isError, refetch } = useFormDetails(id)
  if (isError)
    return (
      <div role="alert">
        {t("catalog.loadError")}{" "}
        <Button
          className="h-10 px-4"
          variant="outline"
          onClick={() => void refetch()}
        >
          {t("catalog.retry")}
        </Button>
      </div>
    )
  if (!data) return <p role="status">{t("catalog.loading")}</p>
  return (
    <>
      <dl className="grid grid-cols-[auto_1fr] gap-x-6 gap-y-3 text-sm wrap-anywhere [&>dd]:justify-self-end [&>dt]:text-muted-foreground">
        <dt>{t("catalog.type")}</dt>
        <dd>{t(`inbox.${formTypeKey(data.type)}`)}</dd>
        <dt>{t("catalog.name")}</dt>
        <dd>{data.name}</dd>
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
      <section className="mt-5 border-t pt-4">
        <h3 className="mb-3 font-semibold">{t("catalog.policy.heading")}</h3>
        {!data.policy ? (
          <p className="text-sm text-muted-foreground">
            {t("catalog.policy.empty")}
          </p>
        ) : (
          <dl className="grid grid-cols-[auto_1fr] gap-x-6 gap-y-3 text-sm wrap-anywhere [&>dd]:justify-self-end [&>dt]:text-muted-foreground">
            {data.policy.description && (
              <>
                <dt>{t("catalog.policy.description")}</dt>
                <dd className="whitespace-pre-wrap">
                  {data.policy.description}
                </dd>
              </>
            )}
            {data.policy &&
              (data.policy.limitValue != null || data.policy.limitUnit) && (
                <>
                  <dt>{t("catalog.policy.limitValue")}</dt>
                  <dd>
                    {data.policy.limitValue}{" "}
                    {data.policy.limitUnit &&
                      t(`catalog.policy.${data.policy.limitUnit}`)}
                  </dd>
                </>
              )}
            {data.policy?.limitPeriod && (
              <>
                <dt>{t("catalog.policy.limitPeriod")}</dt>
                <dd>{t(`catalog.policy.${data.policy.limitPeriod}`)}</dd>
              </>
            )}
            {data.policy?.legalBasis && (
              <>
                <dt>{t("catalog.policy.legalBasis")}</dt>
                <dd className="whitespace-pre-wrap">
                  {data.policy.legalBasis}
                </dd>
              </>
            )}
          </dl>
        )}
      </section>
    </>
  )
}
