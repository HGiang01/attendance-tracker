import { useTranslation } from "react-i18next"
import { useState } from "react"
import {
  Building2,
  Eye,
  EyeOff,
  IdCard,
  Lock,
  Mail,
  MapPin,
  Phone,
} from "lucide-react"
import { toast } from "@/components/ui/sonner"
import { Button } from "@/components/ui/button"
import { Field, FieldGroup, FieldLabel } from "@/components/ui/field"
import { Input } from "@/components/ui/input"
import {
  InputGroup,
  InputGroupAddon,
  InputGroupButton,
  InputGroupInput,
} from "@/components/ui/input-group"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { Separator } from "@/components/ui/separator"
import { apiErrorToast } from "@/lib/api-error"

import { mockAssignments } from "../api/signup-mock"
import { signup, signupErrorKey } from "../api/signup"

function RequiredMark() {
  return (
    <span aria-hidden="true" className="text-destructive">
      *
    </span>
  )
}

function WorkMode() {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
  return (
    <fieldset>
      <legend className="mb-2 text-sm font-medium">
        {t("mode")} <RequiredMark />
      </legend>
      <div className="grid grid-cols-2 gap-2">
        {[
          { label: t("office"), Icon: Building2, value: "OFFICE" },
          { label: t("field"), Icon: MapPin, value: "FIELD" },
        ].map(({ label, Icon, value }) => (
          <label
            key={value}
            className="flex min-h-10 cursor-pointer items-center justify-center gap-1.5 rounded-lg bg-secondary text-sm font-medium text-secondary-foreground has-checked:bg-primary has-checked:text-primary-foreground has-focus-visible:ring-2 has-focus-visible:ring-ring"
          >
            <input
              className="sr-only"
              type="radio"
              name="default_work_mode"
              value={value}
              defaultChecked={value === "OFFICE"}
              required
            />
            <Icon className="size-4" aria-hidden="true" />
            {label}
          </label>
        ))}
      </div>
    </fieldset>
  )
}

function PersonalInfo() {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
  const [visible, setVisible] = useState(false)
  return (
    <fieldset>
      <legend className="mb-2 text-sm font-medium text-muted-foreground">
        {t("personal")}
      </legend>
      <FieldGroup className="grid gap-3 sm:grid-cols-2">
        <Field className="gap-1.5">
          <FieldLabel htmlFor="fullName">
            {t("fullName")} <RequiredMark />
          </FieldLabel>
          <Input
            className="h-10"
            id="fullName"
            name="full_name"
            autoComplete="name"
            placeholder="Trần Đức Anh"
            required
          />
        </Field>
        <Field className="gap-1.5">
          <FieldLabel htmlFor="identity">
            {t("identity")} <RequiredMark />
          </FieldLabel>
          <InputGroup className="h-10">
            <InputGroupInput
              id="identity"
              name="citizen_id"
              inputMode="numeric"
              pattern="[0-9]{12}"
              maxLength={12}
              placeholder="079095001234"
              required
            />
            <InputGroupAddon>
              <IdCard />
            </InputGroupAddon>
          </InputGroup>
        </Field>
        <Field className="gap-1.5">
          <FieldLabel htmlFor="email">
            {t("email")} <RequiredMark />
          </FieldLabel>
          <InputGroup className="h-10">
            <InputGroupInput
              id="email"
              name="email"
              type="email"
              autoComplete="email"
              placeholder="ducanh.tran@digtranvuong.vn"
              required
            />
            <InputGroupAddon>
              <Mail />
            </InputGroupAddon>
          </InputGroup>
        </Field>
        <Field className="gap-1.5">
          <FieldLabel htmlFor="phone">
            {t("phone")}{" "}
            <span className="font-normal text-muted-foreground">
              {t("optional")}
            </span>
          </FieldLabel>
          <InputGroup className="h-10">
            <InputGroupInput
              id="phone"
              name="phone_number"
              pattern="(0|\+84)[0-9]{9}"
              type="tel"
              autoComplete="tel"
              placeholder="0901234567"
            />
            <InputGroupAddon>
              <Phone />
            </InputGroupAddon>
          </InputGroup>
        </Field>
        <Field className="gap-1.5 sm:col-span-2">
          <FieldLabel htmlFor="password">
            {t("password")} <RequiredMark />
          </FieldLabel>
          <InputGroup className="h-10">
            <InputGroupInput
              id="password"
              name="password"
              type={visible ? "text" : "password"}
              autoComplete="new-password"
              placeholder={t("placeholder")}
              required
            />
            <InputGroupAddon>
              <Lock />
            </InputGroupAddon>
            <InputGroupAddon align="inline-end">
              <InputGroupButton
                type="button"
                size="icon-sm"
                aria-label={visible ? t("hide") : t("show")}
                onClick={() => setVisible(!visible)}
              >
                {visible ? <EyeOff /> : <Eye />}
              </InputGroupButton>
            </InputGroupAddon>
          </InputGroup>
        </Field>
      </FieldGroup>
    </fieldset>
  )
}

export function SignupForm() {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
  const [pending, setPending] = useState(false)
  return (
    <form
      aria-label={t("title")}
      className="my-auto flex min-h-[min(56rem,calc(100dvh-8rem))] flex-col justify-evenly gap-4 rounded-xl border bg-card p-4 text-card-foreground shadow-sm sm:p-6"
      onSubmit={async (event) => {
        event.preventDefault()
        if (pending) return
        const form = event.currentTarget
        setPending(true)
        try {
          await toast
            .promise(signup(new FormData(form)), {
              loading: t("pending"),
              success: t("success"),
              error: (error: unknown) =>
                apiErrorToast(error, t(signupErrorKey(error))),
            })
            .unwrap()
          form.reset()
        } catch {
          // Sonner displays the error. Keep the form populated for retry.
        } finally {
          setPending(false)
        }
      }}
    >
      <h1 className="text-2xl font-semibold">{t("title")}</h1>
      <fieldset
        inert={pending}
        className="flex min-w-0 grow flex-col justify-evenly gap-4"
      >
        <WorkMode />
        <Separator />
        <PersonalInfo />
        <Separator />
        <fieldset>
          <legend className="mb-2 text-sm font-medium text-muted-foreground">
            {t("assignment")}
          </legend>
          <FieldGroup className="grid grid-cols-2 gap-3">
            {mockAssignments.map(({ id, label, options }) => (
              <Field key={id} className="min-w-0 gap-1.5 last:col-span-2">
                <FieldLabel htmlFor={id}>
                  {t(label)} <RequiredMark />
                </FieldLabel>
                <NativeSelect
                  id={id}
                  name={id}
                  required
                  className="w-full min-w-0 [&_select]:h-10 [&_select]:truncate"
                >
                  {options.map((option) => (
                    <NativeSelectOption key={option.id} value={option.id}>
                      {"name" in option ? option.name : t(option.label)}
                    </NativeSelectOption>
                  ))}
                </NativeSelect>
              </Field>
            ))}
          </FieldGroup>
        </fieldset>
      </fieldset>
      <Button
        type="submit"
        aria-disabled={pending}
        size="lg"
        className="h-11 translate-y-0!"
      >
        {pending ? t("pending") : t("submit")}
      </Button>
    </form>
  )
}
