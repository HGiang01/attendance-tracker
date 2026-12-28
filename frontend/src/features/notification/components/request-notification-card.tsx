import { Check, Inbox, X } from "lucide-react"
import { useTranslation } from "react-i18next"
import { formTypeKey } from "@/lib/form-categories"
import { cn } from "@/lib/utils"
import type { RequestNotification } from "../api/notification-stream"

const styles = {
  APPROVAL_NEEDED: { icon: Inbox, color: "bg-primary" },
  REQUEST_APPROVED: { icon: Check, color: "bg-emerald-700" },
  REQUEST_REJECTED: { icon: X, color: "bg-red-700" },
} as const

export function RequestNotificationCard({
  notification: { type, formType, requester },
  onOpen,
  onClose,
}: {
  notification: RequestNotification
  onOpen: () => void
  onClose: () => void
}) {
  const { t } = useTranslation("common")
  const { icon: Icon, color } = styles[type]

  return (
    <div className="flex w-full items-stretch border bg-card font-sans text-card-foreground shadow-lg sm:w-(--width)">
      <button
        type="button"
        className="flex min-w-0 flex-1 items-center gap-3 p-3 text-left hover:bg-accent"
        onClick={onOpen}
      >
        <span
          className={cn(
            "grid size-9 shrink-0 place-items-center text-white",
            color
          )}
        >
          <Icon aria-hidden className="size-4" />
        </span>
        <span className="grid min-w-0 gap-0.5">
          <span className="truncate text-sm font-semibold">
            {t(`manager.inbox.${formTypeKey(formType)}`)}
          </span>
          <span className="truncate text-xs text-muted-foreground">
            {type === "APPROVAL_NEEDED" && `${requester} • `}
            {t(`requestNotifications.${type}`)}
          </span>
        </span>
      </button>
      <button
        type="button"
        className="grid w-10 shrink-0 place-items-center text-muted-foreground hover:bg-accent hover:text-foreground"
        aria-label={t("requestNotifications.close")}
        onClick={onClose}
      >
        <X aria-hidden className="size-4" />
      </button>
    </div>
  )
}
