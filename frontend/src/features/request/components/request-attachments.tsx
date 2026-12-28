import { FileText } from "lucide-react"
import { useTranslation } from "react-i18next"
import { PunchPhoto } from "@/features/attendance"

export function RequestAttachments({
  urls,
  retry,
}: {
  urls: string[]
  retry: () => void
}) {
  const { t } = useTranslation("common", { keyPrefix: "submission" })
  return (
    <div className="grid gap-2 sm:grid-cols-2">
      {urls.map((url) => {
        // The signature changes on every load but the object key does not.
        const key = url.split("?")[0]
        return key.endsWith(".pdf") ? (
          <a
            key={key}
            href={url}
            target="_blank"
            rel="noopener noreferrer"
            className="flex h-10 items-center gap-2 border bg-background px-3 text-sm hover:bg-muted"
          >
            <FileText className="size-4" />
            {t("download")}
          </a>
        ) : (
          <figure key={key} className="aspect-video bg-muted/40">
            <PunchPhoto url={url} label={t("attachment")} retry={retry} />
          </figure>
        )
      })}
    </div>
  )
}
