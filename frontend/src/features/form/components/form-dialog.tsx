import { useEffect, useRef, useState, type FormEvent } from "react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import {
  Field,
  FieldGroup,
  FieldLabel,
  FieldDescription,
  FieldError,
} from "@/components/ui/field"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { toast } from "@/components/ui/sonner"
import type { Form } from "../api/get-forms"
import { isAxiosError } from "@/lib/axios"
import { useChangeForm } from "../api/change-form"
import { formCategories } from "@/lib/form-categories"

export type CatalogAction =
  | { kind: "create" }
  | { kind: "child" | "edit" | "remove"; item: Form }
type Props = {
  action: CatalogAction
  onSaved: (item: Form | null) => void
  onClose: () => void
}

export function FormDialog({ action, onSaved, onClose }: Props) {
  const { t } = useTranslation("common")
  const label = useTranslation("common", { keyPrefix: "manager.catalog" }).t
  const dialog = useRef<HTMLDialogElement>(null)
  const mutation = useChangeForm()
  const child = action.kind === "child"
  const editing = action.kind === "edit"
  const removing = action.kind === "remove"
  const [code, setCode] = useState(
    action.kind === "create" ? "" : action.item.code
  )
  const [name, setName] = useState(
    action.kind === "create" ? "" : action.item.name
  )
  const [subName, setSubName] = useState(editing ? action.item.subName : "")
  const [error, setError] = useState("")
  useEffect(() => {
    const element = dialog.current!
    element.showModal()
    return () => element.close()
  }, [])
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (mutation.isPending) return
    setError("")
    const data = { code, name: name.trim(), subName: subName.trim() || null }
    if (!removing && (!name.trim() || (child && !subName.trim()))) {
      setError(label("required"))
      return
    }
    try {
      const saved = await mutation.mutateAsync(
        removing
          ? { action: "remove", id: action.item.id }
          : editing
            ? { action: "edit", id: action.item.id, data }
            : { action: "create", data }
      )
      toast.success(label(removing ? "removed" : "saved"))
      onSaved(saved)
    } catch (error) {
      const status = isAxiosError(error) ? error.response?.status : undefined
      if (status === 409)
        setError(
          label(
            removing
              ? "inUse"
              : editing && code !== action.item.code
                ? "codeConflict"
                : "duplicate"
          )
        )
      else
        setError(
          label(
            status === 403 ? "forbidden" : status === 404 ? "missing" : "failed"
          )
        )
    }
  }

  return (
    <dialog
      ref={dialog}
      aria-labelledby="catalog-title"
      className="fixed inset-0 m-auto max-h-[90dvh] w-[calc(100%-1.5rem)] max-w-md overflow-y-auto border bg-background p-5 text-foreground shadow-lg backdrop:bg-foreground/30"
      onCancel={(e) => {
        e.preventDefault()
        if (!mutation.isPending) onClose()
      }}
    >
      <form onSubmit={submit}>
        <fieldset disabled={mutation.isPending} className="min-w-0">
          <FieldGroup className="gap-4">
            <h2 className="text-lg font-semibold" id="catalog-title">
              {label(action.kind)}
            </h2>
            {removing ? (
              <p className="text-sm [overflow-wrap:anywhere]">
                {label("confirm", {
                  name: action.item.name,
                  subName: action.item.subName,
                })}
              </p>
            ) : (
              <>
                <Field>
                  <FieldLabel htmlFor="catalog-code">
                    {label("code")}
                  </FieldLabel>
                  <NativeSelect
                    id="catalog-code"
                    className="w-full"
                    value={code}
                    disabled={child}
                    required
                    onChange={(e) => setCode(e.target.value)}
                  >
                    <NativeSelectOption value="" disabled>
                      {label("choose")}
                    </NativeSelectOption>
                    {formCategories.map((item) => (
                      <NativeSelectOption key={item.code} value={item.code}>
                        {t(`manager.inbox.${item.key}`)} · {item.code}
                      </NativeSelectOption>
                    ))}
                  </NativeSelect>
                </Field>
                <Field>
                  <FieldLabel htmlFor="catalog-name">
                    {label("name")}
                  </FieldLabel>
                  <Input
                    id="catalog-name"
                    required
                    maxLength={255}
                    value={name}
                    readOnly={child}
                    onChange={(e) => setName(e.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="catalog-sub">
                    {label("subName")}
                  </FieldLabel>
                  <Input
                    id="catalog-sub"
                    required={child}
                    maxLength={255}
                    value={subName}
                    onChange={(e) => setSubName(e.target.value)}
                  />
                  {!child && (
                    <FieldDescription>{label("defaultName")}</FieldDescription>
                  )}
                </Field>
              </>
            )}
            {error && <FieldError>{error}</FieldError>}
            <div className="flex flex-wrap justify-end gap-2">
              <Button type="button" variant="outline" onClick={onClose}>
                {label("cancel")}
              </Button>
              <Button
                type="submit"
                variant={removing ? "destructive" : "default"}
              >
                {label(
                  mutation.isPending ? "pending" : removing ? "delete" : "save"
                )}
              </Button>
            </div>
          </FieldGroup>
        </fieldset>
      </form>
    </dialog>
  )
}
