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
import { formTypeKey, type Form } from "@/lib/form-categories"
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
            className="size-10 rounded-none text-muted-foreground"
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
  const { t: inbox } = useTranslation("common", { keyPrefix: "manager.inbox" })
  const key = formTypeKey(item.type)
  const Icon = icons[key]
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
              {inbox(key)}
            </p>
            <h2
              id={"form-" + item.id}
              className="mt-0.5 truncate text-base leading-[22px] font-semibold"
            >
              {item.name}
            </h2>
          </div>
          <div className="flex shrink-0 items-center gap-2">
            {!item.configured && (
              <IconButton
                hint={t("unconfigured") + ". " + t("setupHint")}
                label={t("unconfigured")}
              >
                <Info className="size-5 text-destructive" aria-hidden />
              </IconButton>
            )}
            {canEdit && (
              <IconButton
                hint={t("setup")}
                label={t("setup")}
                onClick={() => setPanel("workflow")}
              >
                <Settings className="size-5" />
              </IconButton>
            )}
          </div>
        </header>
        <footer className="mt-auto flex items-center gap-2 border-t pt-3">
          {canEdit && (
            <>
              <IconButton
                hint={t("edit")}
                label={t("editItem", { name: item.name })}
                onClick={() => onAction({ kind: "edit", item })}
              >
                <Pencil className="size-5" />
              </IconButton>
              <IconButton
                hint={t("delete")}
                label={t("removeItem", { name: item.name })}
                onClick={() => onAction({ kind: "remove", item })}
              >
                <Trash2 className="size-5" />
              </IconButton>
            </>
          )}
          <Button
            variant="outline"
            className="ml-auto h-10 rounded-none px-3 sm:px-4"
            onClick={() => setPanel("details")}
          >
            {t("details")}
            <ArrowRight className="size-4" aria-hidden />
          </Button>
        </footer>
      </CardContent>
      {panel && (panel === "details" || canEdit) && (
        <FormPanel item={item} mode={panel} onClose={() => setPanel(null)} />
      )}
    </Card>
  )
}
