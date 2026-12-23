import {
  ArrowRight,
  CalendarOff,
  ClockAlert,
  FilePenLine,
  Info,
  MapPin,
  Pencil,
  Plane,
  Settings,
  Timer,
  Trash2,
} from "lucide-react"
import { useState, type ReactNode } from "react"
import { FormPanel } from "./form-panel"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Card, CardContent } from "@/components/ui/card"
import {
  Tooltip,
  TooltipContent,
  TooltipTrigger,
} from "@/components/ui/tooltip"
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

function IconButton({
  label,
  hint,
  onClick,
  children,
}: {
  label: string
  hint: string
  onClick?: () => void
  children: ReactNode
}) {
  const [open, setOpen] = useState(false)
  return (
    <Tooltip open={open} onOpenChange={setOpen}>
      <TooltipTrigger
        render={
          <Button
            variant="outline"
            size="icon"
            className="rounded-none text-muted-foreground"
          />
        }
        aria-label={label}
        closeOnClick={!!onClick}
        onClick={onClick ?? (() => setOpen(true))}
      >
        {children}
      </TooltipTrigger>
      <TooltipContent
        role="tooltip"
        className="max-w-[min(16rem,calc(100vw-2rem))] text-center leading-5"
      >
        {hint}
      </TooltipContent>
    </Tooltip>
  )
}

export function FormCard({ item, canEdit, onAction }: Props) {
  const { t } = useTranslation("common", { keyPrefix: "manager.catalog" })
  const key = formCategories.find(
    (category) => category.code === item.code
  )?.key
  const Icon = key ? icons[key] : FilePenLine
  const [panel, setPanel] = useState<"details" | "workflow" | null>(null)

  return (
    <Card
      role="article"
      aria-labelledby={"form-" + item.id}
      className={cn(
        "min-w-0 rounded-none border ring-0 transition-colors",
        item.configured
          ? "hover:border-primary"
          : "border-destructive/35 hover:border-destructive/55"
      )}
    >
      <CardContent className="flex flex-1 flex-col gap-3">
        <header className="flex items-start gap-3">
          <span className="grid size-10 shrink-0 place-items-center bg-primary text-primary-foreground">
            <Icon className="size-5" aria-hidden />
          </span>
          <div className="min-w-0 flex-1">
            <p className="truncate text-xs font-medium text-muted-foreground">
              {item.name}
            </p>
            <h2
              id={"form-" + item.id}
              className="mt-0.5 truncate text-base leading-[22px] font-semibold"
            >
              {item.subName}
            </h2>
          </div>
          <div className="flex shrink-0 items-center gap-1">
            {!item.configured && (
              <IconButton
                hint={t("unconfigured") + ". " + t("setupHint")}
                label={t("unconfigured")}
              >
                <Info className="text-destructive/75" aria-hidden />
              </IconButton>
            )}
            {canEdit && (
              <IconButton
                hint={t("setup")}
                label={t("setup")}
                onClick={() => setPanel("workflow")}
              >
                <Settings />
              </IconButton>
            )}
          </div>
        </header>
        <footer className="mt-auto flex items-center gap-1 border-t pt-3">
          {canEdit && (
            <>
              <IconButton
                hint={t("edit")}
                label={t("editItem", { name: item.subName })}
                onClick={() => onAction({ kind: "edit", item })}
              >
                <Pencil />
              </IconButton>
              <IconButton
                hint={t("delete")}
                label={t("removeItem", { name: item.subName })}
                onClick={() => onAction({ kind: "remove", item })}
              >
                <Trash2 />
              </IconButton>
            </>
          )}
          <Button
            variant="outline"
            size="sm"
            className="ml-auto h-8 gap-1 rounded-none px-3"
            onClick={() => setPanel("details")}
          >
            {t("details")}
            <ArrowRight className="size-3.5 text-primary" aria-hidden />
          </Button>
        </footer>
      </CardContent>
      {panel && (panel === "details" || canEdit) && (
        <FormPanel item={item} mode={panel} onClose={() => setPanel(null)} />
      )}
    </Card>
  )
}
