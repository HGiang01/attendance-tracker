import { useState } from "react"
import { useTranslation } from "react-i18next"
import { Field, FieldGroup, FieldLabel } from "@/components/ui/field"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { Textarea } from "@/components/ui/textarea"

import {
  policyChoices,
  unitsByFormType,
  type Form,
  type FormPolicy,
} from "../api/get-forms"

export function FormPolicyFields({
  policy,
  formType,
  editing,
}: {
  formType: Form["type"] | ""
  policy?: FormPolicy | null
  editing: boolean
}) {
  const { t } = useTranslation("common", {
    keyPrefix: "manager.catalog.policy",
  })
  const units = formType ? unitsByFormType[formType] : []
  const [selectedUnit, setSelectedUnit] = useState(policy?.limitUnit ?? "")
  const count = selectedUnit === "COUNT" && units.includes("COUNT")
  const periods = policyChoices.limitPeriod.filter(
    (period) => !count || (period !== "PER_EVENT" && period !== "BY_AGREEMENT")
  )
  return (
    <details open={editing} className="border-t pt-3">
      <summary className="cursor-pointer py-1 text-base font-medium">
        {t("title")}
      </summary>
      <FieldGroup className="mt-3 gap-3">
        <Field>
          <FieldLabel htmlFor="description">{t("description")}</FieldLabel>
          <Textarea
            id="description"
            name="description"
            defaultValue={policy?.description ?? ""}
            rows={2}
          />
        </Field>
        <FieldGroup className="grid gap-3 sm:grid-cols-2">
          <Field>
            <FieldLabel htmlFor="limitValue">{t("limitValue")}</FieldLabel>
            <Input
              id="limitValue"
              name="limitValue"
              className="h-10"
              defaultValue={policy?.limitValue ?? ""}
              inputMode={count ? "numeric" : "decimal"}
              pattern="(?=.*[1-9])[0-9]{1,8}([.,][0-9]{1,2})?"
            />
          </Field>
          {(["limitUnit", "limitPeriod"] as const).map((key) => (
            <Field
              key={key}
              className={key === "limitPeriod" ? "sm:col-span-2" : undefined}
            >
              <FieldLabel htmlFor={key}>{t(key)}</FieldLabel>
              <NativeSelect
                id={key}
                name={key}
                disabled={key === "limitUnit" && !formType}
                onChange={
                  key === "limitUnit"
                    ? (event) => setSelectedUnit(event.target.value)
                    : undefined
                }
                defaultValue={policy?.[key] ?? ""}
                className="w-full [&_select]:h-10"
              >
                <NativeSelectOption value="">
                  {t("unspecified")}
                </NativeSelectOption>
                {(key === "limitUnit" ? units : periods).map((value) => (
                  <NativeSelectOption key={value} value={value}>
                    {t(value)}
                  </NativeSelectOption>
                ))}
              </NativeSelect>
            </Field>
          ))}
        </FieldGroup>
        <Field>
          <FieldLabel htmlFor="legalBasis">{t("legalBasis")}</FieldLabel>
          <Textarea
            id="legalBasis"
            name="legalBasis"
            defaultValue={policy?.legalBasis ?? ""}
            rows={2}
          />
        </Field>
      </FieldGroup>
    </details>
  )
}
