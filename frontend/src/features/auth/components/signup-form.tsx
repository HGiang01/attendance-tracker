import { useWorkingDays } from "@/lib/use-working-days"
import { Select } from "@base-ui/react/select"
import { useTranslation } from "react-i18next"
import { useState } from "react"
import {
  Building2,
  ChevronDown,
  Eye,
  EyeOff,
  IdCard,
  Lock,
  Mail,
  MapPin,
  Phone,
  RefreshCw,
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

import { signup, signupErrorKey, useSignupOptions } from "../api/signup"

function RequiredMark() {
  return (
    <span aria-hidden="true" className="text-destructive">
      *
    </span>
  )
}

function WorkMode({ onChange }: { onChange: (field: boolean) => void }) {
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
            className="flex min-h-11 cursor-pointer items-center justify-center gap-1.5 rounded-lg bg-secondary text-sm font-medium text-secondary-foreground has-checked:bg-primary has-checked:text-primary-foreground has-focus-visible:ring-2 has-focus-visible:ring-ring"
          >
            <input
              className="sr-only"
              type="radio"
              name="default_work_mode"
              value={value}
              defaultChecked={value === "OFFICE"}
              onChange={() => onChange(value === "FIELD")}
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

function PasswordField({ confirm = false }: { confirm?: boolean }) {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
  const [visible, setVisible] = useState(false)
  const id = confirm ? "confirmPassword" : "password"
  return (
    <Field className="gap-1.5">
      <FieldLabel htmlFor={id}>
        {t(id)} <RequiredMark />
      </FieldLabel>
      <InputGroup className="h-11">
        <InputGroupInput
          id={id}
          name={confirm ? undefined : "password"}
          type={visible ? "text" : "password"}
          autoComplete="new-password"
          placeholder={t(confirm ? "confirmPlaceholder" : "placeholder")}
          required
        />
        <InputGroupAddon>
          <Lock />
        </InputGroupAddon>
        <InputGroupAddon align="inline-end">
          <InputGroupButton
            type="button"
            size="icon-sm"
            aria-label={
              confirm
                ? t(visible ? "hideConfirm" : "showConfirm")
                : t(visible ? "hide" : "show")
            }
            onClick={() => setVisible(!visible)}
          >
            {visible ? <EyeOff /> : <Eye />}
          </InputGroupButton>
        </InputGroupAddon>
      </InputGroup>
    </Field>
  )
}

function PersonalInfo() {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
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
            className="h-11"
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
          <InputGroup className="h-11">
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
          <InputGroup className="h-11">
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
          <InputGroup className="h-11">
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
        <PasswordField />
        <PasswordField confirm />
      </FieldGroup>
    </fieldset>
  )
}

export function SignupForm() {
  const { t } = useTranslation("auth", { keyPrefix: "signup" })
  const { formatDays } = useWorkingDays()
  const [pending, setPending] = useState(false)
  const [projectId, setProjectId] = useState("")
  const assignments = useSignupOptions()
  const {
    positions: allPositions = [],
    managers: allManagers = [],
    projects = [],
  } = assignments.data ?? {}
  const [isField, setIsField] = useState(false)
  const positions = isField
    ? allPositions.filter((item) => item.level === 0)
    : allPositions
  const [positionId, setPositionId] = useState("")
  const level = positions.find((item) => item.id === positionId)?.level
  const managerLevel = level === undefined || level === 2 ? null : level + 1
  const managers = allManagers.filter((item) => item.level === managerLevel)
  const [managerId, setManagerId] = useState("")
  const manager = managers.find((item) => item.id === managerId)
  const assignmentStatus = assignments.isPending
    ? t("loadingProjects")
    : assignments.isError && !assignments.data
      ? t("assignmentError")
      : null
  const project = projects.find((item) => item.id === projectId)
  const shifts = project?.shifts ?? []
  const projectPrompt =
    assignmentStatus ?? (projects.length ? t("chooseProject") : t("noProjects"))
  return (
    <form
      aria-label={t("title")}
      className="auth-form"
      onInput={(event) => {
        const field = event.target
        if (
          field instanceof HTMLInputElement &&
          field.autocomplete === "new-password"
        ) {
          event.currentTarget
            .querySelector<HTMLInputElement>("#confirmPassword")
            ?.setCustomValidity("")
        }
      }}
      onSubmit={async (event) => {
        event.preventDefault()
        if (pending || !shifts.length || !positions.length) return
        const form = event.currentTarget
        const confirmation =
          form.querySelector<HTMLInputElement>("#confirmPassword")!
        const data = new FormData(form)
        if (confirmation.value !== data.get("password")) {
          confirmation.setCustomValidity(t("passwordMismatch"))
          confirmation.reportValidity()
          return
        }
        setPending(true)
        try {
          await toast
            .promise(signup(data), {
              loading: t("pending"),
              success: t("success"),
              error: (error: unknown) =>
                apiErrorToast(error, t(signupErrorKey(error))),
            })
            .unwrap()
          form.reset()
          setIsField(false)
          setProjectId("")
          setPositionId("")
          setManagerId("")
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
        className="flex min-w-0 grow flex-col justify-evenly"
      >
        <WorkMode
          onChange={(field) => {
            setIsField(field)
            if (field && level !== 0) {
              setPositionId("")
              setManagerId("")
            }
          }}
        />
        <Separator />
        <PersonalInfo />
        <Separator />
        <fieldset>
          <legend className="mb-2 w-full text-sm font-medium text-muted-foreground">
            <span className="flex items-center justify-between gap-2">
              {t("assignment")}
              {assignments.isError && (
                <Button
                  type="button"
                  variant="ghost"
                  className="text-foreground"
                  onClick={() => void assignments.refetch()}
                >
                  <RefreshCw aria-hidden />
                  {t("retry")}
                </Button>
              )}
            </span>
          </legend>
          <FieldGroup className="grid grid-cols-2 gap-3">
            <Field className="min-w-0 gap-1.5">
              <FieldLabel htmlFor="position_id">
                {t("position")} <RequiredMark />
                {level !== undefined && (
                  <span className="rounded bg-muted px-1.5 py-0.5 text-xs text-muted-foreground">
                    {t("level", { level })}
                  </span>
                )}
              </FieldLabel>
              <NativeSelect
                id="position_id"
                name="position_id"
                required
                value={positionId}
                onChange={(event) => {
                  setPositionId(event.target.value)
                  setManagerId("")
                }}
                disabled={!positions.length}
                className="w-full min-w-0 [&_select]:h-11 [&_select]:truncate"
              >
                <NativeSelectOption value="" disabled>
                  {assignmentStatus ??
                    (positions.length ? t("choosePosition") : t("noPositions"))}
                </NativeSelectOption>
                {[0, 1, 2].map((level) => {
                  const group = positions.filter((item) => item.level === level)
                  if (!group.length) return null
                  return (
                    <optgroup key={level} label={t("level", { level })}>
                      {group.map((position) => (
                        <NativeSelectOption
                          key={position.id}
                          value={position.id}
                        >
                          {position.name}
                        </NativeSelectOption>
                      ))}
                    </optgroup>
                  )
                })}
              </NativeSelect>
            </Field>
            <Field className="min-w-0 gap-1.5">
              <FieldLabel htmlFor="manager_id">
                {t("manager")}
                {managerLevel !== null && (
                  <span className="rounded bg-muted px-1.5 py-0.5 text-xs text-muted-foreground">
                    {t("level", { level: managerLevel })}
                  </span>
                )}
              </FieldLabel>
              <Select.Root
                name="manager_id"
                value={manager?.id ?? ""}
                onValueChange={(value) => setManagerId(value ?? "")}
                disabled={!managers.length}
              >
                <Select.Trigger
                  id="manager_id"
                  className="flex h-11 w-full items-center justify-between gap-2 rounded-lg border border-input px-2.5 text-sm outline-none focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-50 dark:bg-input/30"
                >
                  <span className="truncate">
                    {manager?.name ??
                      assignmentStatus ??
                      (level === undefined
                        ? t("choosePosition")
                        : level === 2
                          ? t("adminReview")
                          : managers.length
                            ? t("chooseManager")
                            : t("unavailable"))}
                  </span>
                  <ChevronDown
                    aria-hidden
                    className="size-4 shrink-0 text-muted-foreground"
                  />
                </Select.Trigger>
                <Select.Portal>
                  <Select.Positioner
                    alignItemWithTrigger={false}
                    sideOffset={4}
                    align="end"
                    className="z-50"
                  >
                    <Select.Popup className="max-h-[min(20rem,var(--available-height))] w-[min(22rem,var(--available-width))] overflow-y-auto rounded-lg border bg-popover p-1 text-sm text-popover-foreground shadow-md">
                      {[{ id: "", name: t("noManager") }, ...managers].map(
                        (item) => (
                          <Select.Item
                            key={item.id}
                            value={item.id}
                            className="cursor-pointer rounded-md px-3 py-2 outline-none data-highlighted:bg-accent data-highlighted:text-accent-foreground data-selected:font-semibold"
                          >
                            <Select.ItemText className="block wrap-anywhere">
                              {item.name}
                            </Select.ItemText>
                            {item.id && (
                              <span className="block text-xs font-normal wrap-anywhere text-muted-foreground">
                                ID: {item.id}
                              </span>
                            )}
                          </Select.Item>
                        )
                      )}
                    </Select.Popup>
                  </Select.Positioner>
                </Select.Portal>
              </Select.Root>
            </Field>
            {managerLevel !== null && !managers.length && !assignmentStatus && (
              <p
                role="status"
                className="col-span-2 text-sm text-muted-foreground"
              >
                {t("noActiveManager", { level: managerLevel })}
              </p>
            )}
            <Field className="min-w-0 gap-1.5">
              <FieldLabel htmlFor="default_project_id">
                {t("project")} <RequiredMark />
              </FieldLabel>
              <NativeSelect
                id="default_project_id"
                name="default_project_id"
                className="w-full min-w-0 [&_select]:h-11 [&_select]:truncate"
                required
                disabled={!projects.length}
                value={project?.id ?? ""}
                onChange={(event) => setProjectId(event.target.value)}
              >
                <NativeSelectOption value="" disabled>
                  {projectPrompt}
                </NativeSelectOption>
                {projects.map((item) => (
                  <NativeSelectOption key={item.id} value={item.id}>
                    {item.name}
                  </NativeSelectOption>
                ))}
              </NativeSelect>
            </Field>
            <Field className="min-w-0 gap-1.5">
              <FieldLabel htmlFor="default_shift_id">
                {t("shift")} <RequiredMark />
              </FieldLabel>
              <NativeSelect
                key={project?.id}
                id="default_shift_id"
                name="default_shift_id"
                className="w-full min-w-0 [&_select]:h-11 [&_select]:truncate"
                required
                disabled={!shifts.length}
                defaultValue=""
              >
                <NativeSelectOption value="" disabled>
                  {project && !shifts.length ? t("noShifts") : t("chooseShift")}
                </NativeSelectOption>
                {shifts.map((shift) => (
                  <NativeSelectOption key={shift.id} value={shift.id}>
                    {shift.name} ({shift.startTime.slice(0, 5)} –{" "}
                    {shift.endTime.slice(0, 5)})
                    {shift.workingDays?.length
                      ? " · " + formatDays(shift.workingDays)
                      : ""}
                  </NativeSelectOption>
                ))}
              </NativeSelect>
            </Field>
          </FieldGroup>
        </fieldset>
      </fieldset>
      <Button
        type="submit"
        aria-disabled={pending}
        disabled={!shifts.length || !positions.length}
        size="lg"
        className="h-11 translate-y-0!"
      >
        {pending ? t("pending") : t("submit")}
      </Button>
    </form>
  )
}
