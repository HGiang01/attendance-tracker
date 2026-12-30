import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"

export function LoadState({
  failed,
  onRetry,
}: {
  failed: boolean
  onRetry: () => void
}) {
  const { t } = useTranslation("admin")
  if (!failed) return <p role="status">{t("loading")}</p>
  return (
    <div role="alert" className="grid justify-items-center gap-3 border p-6">
      {t("loadFailed")}
      <Button className="h-10" onClick={onRetry}>
        {t("retry")}
      </Button>
    </div>
  )
}
