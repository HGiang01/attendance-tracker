import { useRef, useState } from "react"
import { ImageOff, Maximize2, RefreshCw, X } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
type PhotoProps = {
  url?: string | null
  label: string
  retry: () => void
}

export function PunchPhoto({ url, label, retry }: PhotoProps) {
  const { t } = useTranslation("attendance")
  const dialog = useRef<HTMLDialogElement>(null)
  // Signed links change on every load, so a new link gets another attempt.
  const [failedUrl, setFailedUrl] = useState<string>()
  const [open, setOpen] = useState(false)

  if (!url)
    return (
      <div className="flex size-full flex-col items-center justify-center gap-1 border border-dashed text-xs text-muted-foreground">
        <ImageOff className="size-4" />
        {t("calendar.noPhoto")}
      </div>
    )

  if (failedUrl === url)
    return (
      <Button
        variant="outline"
        className="size-full"
        aria-label={t("calendar.reloadPhoto")}
        onClick={retry}
      >
        <RefreshCw />
        {t("retry")}
      </Button>
    )

  return (
    <>
      <button
        type="button"
        aria-label={label}
        aria-haspopup="dialog"
        className="relative block size-full cursor-zoom-in focus-visible:ring-2 focus-visible:ring-ring"
        onClick={() => {
          setOpen(true)
          dialog.current?.showModal()
        }}
      >
        <img
          src={url}
          alt={label}
          className="absolute inset-0 size-full object-cover"
          onError={() => setFailedUrl(url)}
        />
        <Maximize2 className="absolute right-1.5 bottom-1.5 size-5 bg-background/80 p-1" />
      </button>
      <dialog
        ref={dialog}
        aria-label={label}
        onClose={() => setOpen(false)}
        className="fixed inset-0 m-auto w-fit max-w-[94vw] border bg-card text-card-foreground backdrop:bg-black/80"
      >
        <div className="flex items-center justify-between gap-4 px-3 py-2">
          <strong className="text-sm">{label}</strong>
          <Button
            variant="ghost"
            size="icon"
            aria-label={t("calendar.closePhoto")}
            onClick={() => dialog.current?.close()}
          >
            <X />
          </Button>
        </div>
        {open && (
          <img
            src={url}
            alt={label}
            className="max-h-[78dvh] max-w-full object-contain"
            onError={() => setFailedUrl(url)}
          />
        )}
      </dialog>
    </>
  )
}
