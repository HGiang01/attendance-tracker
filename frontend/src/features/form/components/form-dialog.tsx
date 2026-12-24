import { useEffect, useRef, useState, type FormEvent } from "react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import {
  Field,
  FieldGroup,
  FieldLabel,
  FieldError,
} from "@/components/ui/field"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { toast } from "@/components/ui/sonner"
import {
  policyChoices,
  useFormDetails,
  type Form,
  type FormPolicy,
} from "../api/get-forms"
import { isAxiosError } from "@/lib/axios"
import { useChangeForm } from "../api/change-form"
import { FormPolicyFields } from "./form-policy-fields"
import { formCategories } from "@/lib/form-categories"

export type CatalogAction =
  { kind: "create" } | { kind: "edit" | "remove"; item: Form }
type Props = {
  action: CatalogAction
  onSaved: (item: Form | null) => void
  onClose: () => void
}

function readPolicy(form: HTMLFormElement, editing: boolean) {
  const fields = new FormData(form)
  const text = (key: string) => fields.get(key)?.toString().trim() || null
  const value = text("limitValue")?.replace(",", ".")
  const policy = {
    description: text("description"),
    limitValue: value ? Number(value) : null,
    limitUnit:
      policyChoices.limitUnit.find((unit) => unit === text("limitUnit")) ??
      null,
    limitPeriod:
      policyChoices.limitPeriod.find(
        (period) => period === text("limitPeriod")
      ) ?? null,
    legalBasis: text("legalBasis"),
  }
  return editing || Object.values(policy).some((value) => value !== null)
    ? policy
    : undefined
}

function invalidLimitField(policy: FormPolicy) {
  const { limitValue, limitUnit, limitPeriod } = policy
  if (limitPeriod === "BY_AGREEMENT") {
    return limitValue != null || limitUnit ? "limitPeriod" : null
  }
  if (
    limitUnit === "COUNT" &&
    limitValue != null &&
    !Number.isInteger(limitValue)
  )
    return "limitValue"
  if (limitUnit === "COUNT" && limitPeriod === "PER_EVENT") return "limitPeriod"
  if (limitValue == null && !limitUnit && !limitPeriod) return null
  if (limitValue == null) return "limitValue"
  if (!limitUnit) return "limitUnit"
  return limitPeriod ? null : "limitPeriod"
}

export function FormDialog({ action, onSaved, onClose }: Props) {
  const { t } = useTranslation("common")
  const label = useTranslation("common", { keyPrefix: "manager.catalog" }).t
  const dialog = useRef<HTMLDialogElement>(null)
  const mutation = useChangeForm()
  const editing = action.kind === "edit"
  const details = useFormDetails(editing ? action.item.id : undefined)
  const waitingForPolicy = editing && !details.data
  const removing = action.kind === "remove"
  const [type, setType] = useState<Form["type"] | "">(
    action.kind === "create" ? "" : action.item.type
  )
  const [name, setName] = useState(
    action.kind === "create" ? "" : action.item.name
  )
  const [error, setError] = useState("")
  useEffect(() => {
    const element = dialog.current!
    element.showModal()
    return () => element.close()
  }, [])
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (mutation.isPending || waitingForPolicy) return
    setError("")
    if (!type) return
    const data = {
      type,
      name: name.trim(),
      policy: readPolicy(event.currentTarget, editing),
    }
    if (!removing && !name.trim()) {
      setError(label("required"))
      return
    }
    const invalidField = data.policy && invalidLimitField(data.policy)
    if (invalidField) {
      const section = event.currentTarget.querySelector("details")
      if (section) section.open = true
      event.currentTarget
        .querySelector<HTMLElement>(`#${invalidField}`)
        ?.focus()
      setError(
        label(
          data.policy?.limitPeriod === "BY_AGREEMENT"
            ? "policy.agreementError"
            : data.policy?.limitUnit === "COUNT"
              ? "policy.countError"
              : "policy.incomplete"
        )
      )
      return
    }
    try {
      const saved = await mutation.mutateAsync(
        removing
          ? { action: "remove", id: action.item.id }
          : editing
            ? { action: "edit", id: action.item.id, data }
            : {
                action: "create",
                data,
              }
      )
      toast.success(label(removing ? "removed" : "saved"))
      onSaved(saved)
    } catch (error) {
      const response = isAxiosError<{ errorCode?: string }>(error)
        ? error.response
        : undefined
      const status = response?.status
      const errorCode = response?.data?.errorCode
      if (errorCode === "FORM_ALREADY_EXISTS") setError(label("duplicate"))
      else if (errorCode === "UNSUPPORTED_FORM_UNIT")
        setError(label("policy.unitError"))
      else if (errorCode === "INVALID_FORM_COUNT")
        setError(label("policy.countError"))
      else if (errorCode === "INVALID_FORM_LIMIT")
        setError(label("policy.incomplete"))
      else if (errorCode === "FORM_IN_USE")
        setError(label(removing ? "inUse" : "typeConflict"))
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
      className="fixed inset-0 m-auto max-h-[90dvh] w-[calc(100%-1.5rem)] max-w-lg overflow-y-auto border bg-background p-5 text-foreground shadow-lg backdrop:bg-foreground/30"
      onCancel={(e) => {
        e.preventDefault()
        if (!mutation.isPending) onClose()
      }}
    >
      <form onSubmit={submit} onChange={() => setError("")}>
        <fieldset disabled={mutation.isPending} className="min-w-0">
          <FieldGroup className="gap-4">
            <h2 className="text-lg font-semibold" id="catalog-title">
              {label(action.kind)}
            </h2>
            {removing ? (
              <p className="text-sm [overflow-wrap:anywhere]">
                {label("confirm", {
                  name: action.item.name,
                })}
              </p>
            ) : (
              <>
                <Field>
                  <FieldLabel htmlFor="catalog-type">
                    {label("type")}
                  </FieldLabel>
                  <NativeSelect
                    id="catalog-type"
                    className="w-full [&_select]:h-10"
                    value={type}
                    required
                    onChange={(e) => setType(e.target.value as Form["type"])}
                  >
                    <NativeSelectOption value="" disabled>
                      {label("choose")}
                    </NativeSelectOption>
                    {formCategories.map((item) => (
                      <NativeSelectOption key={item.type} value={item.type}>
                        {t(`manager.inbox.${item.key}`)}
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
                    className="h-10"
                    required
                    maxLength={255}
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                  />
                </Field>
                {waitingForPolicy ? (
                  details.isError ? (
                    <div
                      role="alert"
                      className="flex items-center justify-between gap-2"
                    >
                      {label("loadError")}
                      <Button
                        type="button"
                        variant="outline"
                        className="h-10 px-4"
                        onClick={() => void details.refetch()}
                      >
                        {label("retry")}
                      </Button>
                    </div>
                  ) : (
                    <p role="status">{label("loading")}</p>
                  )
                ) : (
                  <FormPolicyFields
                    formType={type}
                    editing={editing}
                    policy={details.data?.policy}
                  />
                )}
              </>
            )}
            {error && <FieldError>{error}</FieldError>}
            <div className="flex flex-wrap justify-end gap-2">
              <Button
                type="button"
                className="h-10 min-w-20 px-4"
                variant="outline"
                onClick={onClose}
              >
                {label("cancel")}
              </Button>
              <Button
                type="submit"
                className="h-10 min-w-20 px-4"
                disabled={waitingForPolicy}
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
