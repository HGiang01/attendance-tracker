import {
  CalendarOff,
  CircleAlert,
  ClockAlert,
  FilePenLine,
  GitBranch,
  MapPin,
  Pencil,
  Plane,
  Plus,
  Timer,
  Trash2,
} from "lucide-react"
import { Link } from "react-router"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Card, CardContent } from "@/components/ui/card"
import { cn } from "@/lib/utils"
import { formCategories, type Form } from "@/lib/form-categories"
import type { CatalogAction } from "./form-dialog"

const icons = {
  leave: CalendarOff,
  lateEarly: ClockAlert,
  correction: FilePenLine,
  travel: Plane,
  field: MapPin,
  overtime: Timer,
}
type Props = {
  item: Form
  canEdit: boolean
  onAction: (action: CatalogAction) => void
}

export function FormCard({ item, canEdit, onAction }: Props) {
  const { t } = useTranslation("common", { keyPrefix: "manager.catalog" })
  const key = formCategories.find(
    (category) => category.code === item.code
  )?.key
  const Icon = key ? icons[key] : FilePenLine
  const workflowUrl = "/manager/workflows?formId=" + item.id

  return (
    <Card
      role="article"
      aria-labelledby={"form-" + item.id}
      size="sm"
      className="min-w-0 rounded-none border"
    >
      <CardContent className="flex flex-1 flex-col gap-4">
        <header className="flex items-center gap-3">
          <span className="grid size-10 shrink-0 place-items-center bg-primary text-primary-foreground">
            <Icon className="size-5" aria-hidden />
          </span>
          <div className="min-w-0">
            <p className="text-xs [overflow-wrap:anywhere] text-muted-foreground">
              {item.name}
            </p>
            <h2
              id={"form-" + item.id}
              className="text-base font-semibold [overflow-wrap:anywhere]"
            >
              {item.subName}
            </h2>
          </div>
        </header>
        <div
          className={cn(
            "mt-auto flex items-start gap-2 border p-3",
            item.configured
              ? "bg-muted/40"
              : "border-destructive/40 bg-destructive/5 text-destructive"
          )}
        >
          {item.configured ? (
            <GitBranch className="mt-0.5 size-4 shrink-0" aria-hidden />
          ) : (
            <CircleAlert className="mt-0.5 size-4 shrink-0" aria-hidden />
          )}
          <div className="min-w-0">
            <p className="font-medium">
              {t(item.configured ? "applied" : "unconfigured")}
            </p>
            {!item.configured ? (
              <p className="mt-1 text-xs leading-5">{t("setupHint")}</p>
            ) : (
              canEdit &&
              item.workflowName && (
                <p className="mt-1 text-xs leading-5 [overflow-wrap:anywhere]">
                  {item.workflowName}
                </p>
              )
            )}
          </div>
        </div>
        {canEdit && (
          <footer className="flex flex-wrap items-center gap-1 border-t pt-2">
            <Button
              variant="link"
              nativeButton={false}
              render={<Link to={workflowUrl} />}
              className="mr-auto px-0"
            >
              {t(item.configured ? "viewWorkflow" : "setup")}
            </Button>
            <Button
              variant="ghost"
              size="icon-lg"
              aria-label={t("addTo", { name: item.name })}
              title={t("addChild")}
              onClick={() => onAction({ kind: "child", item })}
            >
              <Plus />
            </Button>
            <Button
              variant="ghost"
              size="icon-lg"
              aria-label={t("editItem", { name: item.subName })}
              title={t("edit")}
              onClick={() => onAction({ kind: "edit", item })}
            >
              <Pencil />
            </Button>
            <Button
              variant="ghost"
              size="icon-lg"
              aria-label={t("removeItem", { name: item.subName })}
              title={t("delete")}
              onClick={() => onAction({ kind: "remove", item })}
            >
              <Trash2 />
            </Button>
          </footer>
        )}
      </CardContent>
    </Card>
  )
}
