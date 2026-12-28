import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { formTypeKey } from "@/lib/form-categories"
import type { Approval } from "../request-categories"
import { requestPeriod } from "../request-display"
import { ConfirmDialog } from "@/components/shared/confirm-dialog"

export function DecisionButton({
  item,
  action,
  label,
  disabled,
  onDecide,
}: {
  item: Approval
  action: "approve" | "reject"
  label: string
  disabled: boolean
  onDecide: (action: "approve" | "reject") => void
}) {
  const { t } = useTranslation("common", { keyPrefix: "manager.inbox" })
  const reject = action === "reject"
  return (
    <ConfirmDialog
      trigger={
        <Button
          variant={reject ? "outline" : "default"}
          className="h-10"
          disabled={disabled}
        >
          {label}
        </Button>
      }
      title={t(action)}
      description={[
        item.requester,
        t(formTypeKey(item.type)),
        requestPeriod(item.startAt, item.endAt),
      ].join(" • ")}
      destructive={reject}
      onConfirm={() => onDecide(action)}
    />
  )
}
