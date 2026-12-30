import { RotateCcw } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { adminErrorKey } from "../admin-error"
import { useRemainingFiles, useRetryFiles } from "../api/month-data"

export function RemainingFiles() {
  const { t } = useTranslation("admin")
  const files = useRemainingFiles()
  const retry = useRetryFiles()

  if (!files.data?.remaining) return null
  return (
    <section className="grid gap-3 border bg-card p-4 sm:p-6">
      <p role="status" className="font-medium">
        {t("deletion.remaining", { count: files.data.remaining })}
      </p>
      {files.data.failed.length > 0 && (
        <ul className="max-h-60 divide-y overflow-y-auto border text-sm wrap-anywhere">
          {files.data.failed.map(({ objectKey, error }) => (
            <li key={objectKey} className="p-3">
              {objectKey}
              <span className="block text-xs text-destructive">{error}</span>
            </li>
          ))}
        </ul>
      )}
      <Button
        variant="outline"
        className="h-10 sm:justify-self-start"
        disabled={retry.isPending}
        onClick={() =>
          retry.mutate(undefined, {
            onError: (error) => toast.error(t(adminErrorKey(error))),
          })
        }
      >
        <RotateCcw />
        {t("retry")}
      </Button>
    </section>
  )
}
