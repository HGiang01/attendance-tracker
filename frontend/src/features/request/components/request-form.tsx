import { addDays, format, parseISO } from "date-fns"
import { useRef, useState, type FormEvent } from "react"
import { useTranslation } from "react-i18next"
import { useNavigate } from "react-router"
import { Button } from "@/components/ui/button"
import {
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
} from "@/components/ui/field"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { toast } from "@/components/ui/sonner"
import { Textarea } from "@/components/ui/textarea"
import { api, isAxiosError } from "@/lib/axios"
import { formCategories, formTypeKey, type Form } from "@/lib/form-categories"
import { RequestAttachment } from "./request-attachment"
import { RequestLimitNotice } from "./request-limit-notice"
import { useProjectOptions } from "../use-project-options"
import { RequestPeriodFields, type RequestPeriod } from "./request-period"

type Option = { id: string; name: string }
type Props = {
  forms: Form[]
  initialType?: string | null
  loading?: boolean
  loadFailed: boolean
  projectId: string
  canTravel: boolean
  shiftStart: string
  shiftEnd: string
}
type Preview = { hours: number; approvalLevel: number; approvers: Option[] }
const selectStyle = "w-full min-w-0 [&_select]:h-10"
const blankPeriod = { startDate: "", endDate: "", startTime: "", endTime: "" }

const submitErrors = {
  NO_MATCHING_WORKFLOW_RULE: "noMatch",
  REQUEST_SCHEDULE_CONFLICT: "overlap",
  FULL_SHIFT_ABSENCE: "fullShiftAbsence",
  OVERTIME_DURING_SHIFT: "overtimeDuringShift",
} as const

export function RequestForm({
  projectId,
  canTravel,
  shiftStart,
  shiftEnd,
  forms,
  initialType,
  loading,
  loadFailed,
}: Props) {
  const { t } = useTranslation("common", { keyPrefix: "submission" })
  const { t: inbox } = useTranslation("common", { keyPrefix: "manager.inbox" })
  const navigate = useNavigate()
  const [chosenId, setId] = useState<string>()
  const [project, setProject] = useState(projectId)
  const [period, setPeriod] = useState(blankPeriod)
  const [shiftId, setShiftId] = useState("")
  const limitWarning = useRef<string | undefined>(undefined)
  const [preview, setPreview] = useState<Preview>()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState("")
  const options = forms.filter(
    (item) => canTravel || !["FIELD", "BUSINESS_TRIP"].includes(item.type)
  )
  const id =
    chosenId ??
    options.find((item) => item.type === initialType && item.configured)?.id ??
    ""
  const selected = options.find((item) => item.id === id)
  const type = selected?.type
  const assignment = type === "FIELD" || type === "BUSINESS_TRIP"
  const multiDay = assignment || type === "LEAVE"
  const needsProject = assignment || type === "OVERTIME"
  const projectOptions = useProjectOptions(needsProject)
  const projects = projectOptions.data ?? []
  const shifts = projects.find((p) => p.id === project)?.shifts ?? []

  function changePeriod(next: RequestPeriod) {
    if (next.startDate && next.startDate !== period.startDate) {
      // Overtime starts after the shift. A full shift would turn late or early into a day off.
      const partial = type === "OVERTIME" || type === "LATE_EARLY"
      next = {
        startDate: next.startDate,
        endDate: next.endDate > next.startDate ? next.endDate : next.startDate,
        startTime:
          next.startTime || (type === "OVERTIME" ? shiftEnd : shiftStart),
        endTime: next.endTime || (partial ? "" : shiftEnd),
      }
    }
    setPeriod(next)
  }

  // Whole-day requests run from midnight to midnight after the last day.
  const startTime = multiDay ? "00:00" : period.startTime
  const endTime = multiDay ? "00:00" : period.endTime
  const endDate = !multiDay
    ? period.startDate
    : period.endDate &&
      format(addDays(parseISO(period.endDate), 1), "yyyy-MM-dd")
  const start =
    period.startDate && startTime ? period.startDate + "T" + startTime : ""
  const end = endDate && endTime ? endDate + "T" + endTime : ""

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy || !selected?.configured) return
    if (!start || !end || end <= start) {
      setError(t("timeError"))
      return
    }
    const data = new FormData(event.currentTarget)
    const details = {
      formId: id,
      startAt: start + ":00+07:00",
      endAt: end + ":00+07:00",
      projectId: needsProject ? project : null,
      shiftId: assignment ? shiftId : null,
    }
    setBusy(true)
    setError("")
    try {
      if (!preview) {
        const result = await api.post<Preview>("/requests/preview", details)
        setPreview(result.data)
        return
      }
      const request = {
        ...details,
        reason: data.get("reason"),
        approverId: data.get("approver"),
      }
      const body = new FormData()
      body.append(
        "request",
        new Blob([JSON.stringify(request)], { type: "application/json" })
      )
      const file = data.get("file")
      if (file instanceof File && file.size) body.append("file", file)
      await api.post("/requests", body)
      toast.success(t("success"), { description: limitWarning.current })
      navigate("/requests")
    } catch (err) {
      const response = isAxiosError<{ errorCode?: string }>(err)
        ? err.response
        : undefined
      if (
        response?.status === 413 ||
        response?.data?.errorCode === "INVALID_IMAGE"
      ) {
        setError(t("fileError"))
      } else {
        const code = response?.data?.errorCode as keyof typeof submitErrors
        setError(t(submitErrors[code] ?? "failed"))
        setPreview(undefined)
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <form
      onSubmit={submit}
      className="mx-auto grid w-full max-w-2xl gap-4 pb-6"
    >
      <header className="grid gap-1">
        <h1 className="text-2xl font-bold tracking-tight">{t("title")}</h1>
        <p className="text-sm leading-relaxed text-muted-foreground">
          {t("intro")}
        </p>
      </header>
      <fieldset
        className="grid min-w-0 gap-4 text-sm"
        disabled={busy}
        onChange={(event) => {
          if (!["approver", "reason", "file"].includes(event.target.name))
            setPreview(undefined)
          setError("")
        }}
      >
        <Field className="min-w-0 border bg-card p-4 sm:p-5">
          <FieldLabel htmlFor="request-form">{t("type")}</FieldLabel>
          <NativeSelect
            id="request-form"
            className={selectStyle}
            required
            value={id}
            disabled={loading || !options.length}
            onChange={(event) => {
              setId(event.target.value)
              setProject(projectId)
              setShiftId("")
              setPeriod(blankPeriod)
            }}
          >
            <NativeSelectOption value="" disabled>
              {t(loading ? "loading" : !options.length ? "empty" : "choose")}
            </NativeSelectOption>
            {options.map((item) => (
              <NativeSelectOption
                key={item.id}
                value={item.id}
                disabled={!item.configured}
              >
                {item.name} · {inbox(formTypeKey(item.type))}
                {!item.configured ? " · " + t("inactive") : ""}
              </NativeSelectOption>
            ))}
          </NativeSelect>
          {loadFailed && <FieldError>{t("failed")}</FieldError>}
        </Field>
        {selected && (
          <FieldGroup
            key={id}
            className="min-w-0 gap-4 border bg-card p-4 sm:p-5"
          >
            <div className="flex items-center justify-between gap-3 border-b pb-3">
              <h2 className="min-w-0 text-lg font-semibold wrap-anywhere">
                {selected.name}
              </h2>
              <span className="shrink-0 font-mono text-xs text-muted-foreground">
                {t("template", {
                  number: String(
                    formCategories.findIndex(
                      (category) => category.type === type
                    ) + 1
                  ).padStart(2, "0"),
                })}
              </span>
            </div>
            {needsProject && (
              <Field>
                <FieldLabel htmlFor="project">{t("project")}</FieldLabel>
                <NativeSelect
                  id="project"
                  className={selectStyle}
                  value={project}
                  disabled={!projectOptions.data}
                  required
                  onChange={(event) => {
                    setProject(event.target.value)
                    setShiftId("")
                  }}
                >
                  <NativeSelectOption value="">
                    {t("chooseOption")}
                  </NativeSelectOption>
                  {projects.map((p) => (
                    <NativeSelectOption key={p.id} value={p.id}>
                      {p.name}
                    </NativeSelectOption>
                  ))}
                </NativeSelect>
                {projectOptions.isError && (
                  <FieldError>{t("projectsFailed")}</FieldError>
                )}
              </Field>
            )}
            {assignment && (
              <Field>
                <FieldLabel htmlFor="shift">{t("shift")}</FieldLabel>
                <NativeSelect
                  id="shift"
                  className={selectStyle}
                  name="shift"
                  value={shiftId}
                  required
                  onChange={(event) => setShiftId(event.target.value)}
                >
                  <NativeSelectOption value="">
                    {t("chooseOption")}
                  </NativeSelectOption>
                  {shifts.map((s) => (
                    <NativeSelectOption key={s.id} value={s.id}>
                      {s.name} ({s.startTime.slice(0, 5)}–
                      {s.endTime.slice(0, 5)})
                    </NativeSelectOption>
                  ))}
                </NativeSelect>
              </Field>
            )}
            <RequestPeriodFields
              period={period}
              onChange={changePeriod}
              multiDay={multiDay}
            />
            <RequestLimitNotice
              warning={limitWarning}
              id={id}
              leave={type === "LEAVE"}
              start={start}
              end={end}
              projectId={assignment ? project : undefined}
              shiftId={assignment ? shiftId : undefined}
            />
            <Field>
              <FieldLabel htmlFor="reason">
                {t(type === "LEAVE" ? "leaveReason" : "reason")}
              </FieldLabel>
              <Textarea
                id="reason"
                name="reason"
                rows={3}
                className="min-h-24 resize-y"
                maxLength={4000}
                placeholder={t(
                  type === "LEAVE" ? "leavePlaceholder" : "placeholder"
                )}
              />
            </Field>
            <RequestAttachment />
            {preview && (
              <Field className="min-w-0 border bg-muted/50 p-3">
                <p>
                  {multiDay
                    ? t("summaryDays", {
                        days: preview.hours / 24,
                        level: preview.approvalLevel,
                      })
                    : t("summary", {
                        hours: preview.hours,
                        level: preview.approvalLevel,
                      })}
                </p>
                {preview.approvers.length ? (
                  <>
                    <FieldLabel htmlFor="approver">{t("approver")}</FieldLabel>
                    <NativeSelect
                      name="approver"
                      id="approver"
                      className={selectStyle}
                      required
                    >
                      <NativeSelectOption value="">
                        {t("chooseOption")}
                      </NativeSelectOption>
                      {preview.approvers.map((a) => (
                        <NativeSelectOption key={a.id} value={a.id}>
                          {a.name} ({a.id})
                        </NativeSelectOption>
                      ))}
                    </NativeSelect>
                  </>
                ) : (
                  <FieldError>{t("none")}</FieldError>
                )}
              </Field>
            )}
            {error && <FieldError>{error}</FieldError>}
            <div className="flex flex-wrap gap-2 border-t pt-4">
              <Button
                variant="outline"
                className="h-11 px-5"
                type="button"
                onClick={() => navigate("/requests")}
              >
                {t("cancel")}
              </Button>
              <Button
                type="submit"
                className="h-11 flex-1 px-4"
                disabled={
                  !selected.configured || preview?.approvers.length === 0
                }
              >
                {t(busy ? "pending" : preview ? "send" : "preview")}
              </Button>
            </div>
          </FieldGroup>
        )}
      </fieldset>
    </form>
  )
}
