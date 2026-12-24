import { useRef, useState } from "react"
import { useTranslation } from "react-i18next"
import { FileCheck, Upload, X } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Field, FieldError, FieldLabel } from "@/components/ui/field"

export function RequestAttachment() {
  const { t } = useTranslation("common", { keyPrefix: "submission" })
  const input = useRef<HTMLInputElement>(null)
  const [name, setName] = useState("")
  const [invalid, setInvalid] = useState(false)

  function clear() {
    if (input.current) input.current.value = ""
    setName("")
    setInvalid(false)
  }

  return (
    <Field data-invalid={invalid}>
      <div className="flex flex-wrap items-center justify-between gap-1">
        <FieldLabel htmlFor="request-file">{t("attachment")}</FieldLabel>
        <span className="text-xs text-muted-foreground">{t("optional")}</span>
      </div>
      <label className="flex cursor-pointer items-center gap-3 border bg-background p-3 focus-within:ring-2 focus-within:ring-ring hover:bg-muted">
        <input
          ref={input}
          className="sr-only"
          id="request-file"
          name="file"
          type="file"
          accept="image/jpeg,image/png,application/pdf"
          aria-invalid={invalid}
          onChange={(event) => {
            const file = event.target.files?.[0]
            if (!file) return clear()
            if (
              !["image/jpeg", "image/png", "application/pdf"].includes(
                file.type
              ) ||
              !file.size ||
              file.size > 5 * 1024 * 1024
            ) {
              clear()
              setInvalid(true)
              return
            }
            setInvalid(false)
            setName(file.name)
          }}
        />
        <span className="grid size-10 shrink-0 place-items-center bg-muted">
          {name ? (
            <FileCheck className="size-5" />
          ) : (
            <Upload className="size-5" />
          )}
        </span>
        <span className="grid min-w-0 gap-1">
          <span className="font-medium">{t("attach")}</span>
          <span className="text-xs text-muted-foreground">{t("formats")}</span>
        </span>
      </label>
      {invalid ? (
        <FieldError>{t("fileError")}</FieldError>
      ) : (
        <div className="flex items-center justify-between gap-2 text-sm text-muted-foreground">
          <span className="min-w-0 wrap-anywhere">{name || t("noFile")}</span>
          {name && (
            <Button
              type="button"
              variant="ghost"
              className="h-10"
              onClick={clear}
            >
              <X />
              {t("removeFile")}
            </Button>
          )}
        </div>
      )}
    </Field>
  )
}
