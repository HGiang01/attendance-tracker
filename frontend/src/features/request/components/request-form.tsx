import type { Form } from "@/lib/form-categories"
import { useState, type FormEvent } from "react"
import { useTranslation } from "react-i18next"
import { useNavigate } from "react-router"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { toast } from "@/components/ui/sonner"
import { api, isAxiosError } from "@/lib/axios"

type Option = { id: string; name: string }
type Props = {
  forms: Form[]
  loadFailed: boolean
  projectId: string
  canTravel: boolean
  projects: (Option & { shifts: Option[] })[]
}
type Preview = { hours: number; approvalLevel: number; approvers: Option[] }

export function RequestForm({
  projectId,
  canTravel,
  projects,
  forms,
  loadFailed,
}: Props) {
  const { t } = useTranslation("common", { keyPrefix: "submission" })
  const navigate = useNavigate()
  const [id, setId] = useState("")
  const [project, setProject] = useState(projectId)
  const [preview, setPreview] = useState<Preview>()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState("")
  const code = forms.find((item) => item.id === id)?.code
  const assignment = code === "FIELD" || code === "BUSINESS_TRIP"
  const needsProject = assignment || code === "OVERTIME"
  const needsEvidence = code === "ATTENDANCE_ADJUSTMENT"

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (busy) return
    const data = new FormData(e.currentTarget)
    const draft = {
      requestTypeId: id,
      startAt: data.get("start") + ":00+07:00",
      endAt: data.get("end") + ":00+07:00",
      reason: data.get("reason"),
      projectId: needsProject ? project : null,
      shiftId: data.get("shift"),
      evidenceUrls: needsEvidence ? [data.get("url")] : [],
    }
    setBusy(true)
    setError("")
    try {
      if (preview) {
        await api.post("/requests", { draft, approverId: data.get("approver") })
        toast.success(t("success"))
        navigate("/account")
      } else {
        const result = await api.post<Preview>("/requests/preview", draft)
        setPreview(result.data)
      }
    } catch (err) {
      const status = isAxiosError(err) ? err.response?.status : undefined
      setError(
        t(status === 422 ? "noMatch" : status === 409 ? "overlap" : "failed")
      )
      setPreview(undefined)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form
      onSubmit={submit}
      className="mx-auto grid max-w-2xl gap-4 border bg-card p-4 sm:p-6"
    >
      <h1 className="text-xl font-semibold">{t("title")}</h1>
      <fieldset
        className="grid min-w-0 gap-4 text-sm"
        disabled={busy}
        onChange={(e) => {
          if (e.target.name !== "approver") {
            setPreview(undefined)
            setError("")
          }
        }}
      >
        <label className="grid min-w-0 gap-2">
          {t("type")}
          <NativeSelect
            className="w-full min-w-0"
            required
            value={id}
            onChange={(e) => setId(e.target.value)}
          >
            <NativeSelectOption value="" disabled>
              {t("choose")}
            </NativeSelectOption>
            {forms
              ?.filter(
                (item) =>
                  canTravel || !["FIELD", "BUSINESS_TRIP"].includes(item.code)
              )
              .map((item) => (
                <NativeSelectOption
                  key={item.id}
                  value={item.id}
                  disabled={!item.configured}
                >
                  {item.name}
                  {item.name === item.subName ? "" : " · " + item.subName}
                  {!item.configured ? " · " + t("inactive") : ""}
                </NativeSelectOption>
              ))}
          </NativeSelect>
        </label>
        {loadFailed && <p role="alert">{t("failed")}</p>}
        <div className="grid gap-3 sm:grid-cols-2">
          {(["start", "end"] as const).map((key) => (
            <label key={key} className="grid min-w-0 gap-2">
              {t(key)}
              <Input name={key} type="datetime-local" required />
            </label>
          ))}
        </div>
        {needsProject && (
          <label className="grid gap-2">
            {t("project")}
            <NativeSelect
              className="w-full"
              value={project}
              required
              onChange={(e) => setProject(e.target.value)}
            >
              <NativeSelectOption value="">{t("choose")}</NativeSelectOption>
              {projects.map((p) => (
                <NativeSelectOption key={p.id} value={p.id}>
                  {p.name}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          </label>
        )}
        {assignment && (
          <label className="grid gap-2">
            {t("shift")}
            <NativeSelect
              key={project}
              className="w-full"
              name="shift"
              required
            >
              <NativeSelectOption value="">{t("choose")}</NativeSelectOption>
              {projects
                .find((p) => p.id === project)
                ?.shifts.map((s) => (
                  <NativeSelectOption key={s.id} value={s.id}>
                    {s.name}
                  </NativeSelectOption>
                ))}
            </NativeSelect>
          </label>
        )}
        {needsEvidence && (
          <label className="grid gap-2">
            {t("url")}
            <Input type="url" name="url" required />
          </label>
        )}
        <label className="grid gap-2">
          {t("reason")}
          <Input name="reason" maxLength={4000} />
        </label>
        {preview && (
          <div className="grid min-w-0 gap-3 border bg-muted p-3">
            <p>
              {t("summary", {
                hours: preview.hours,
                level: preview.approvalLevel,
              })}
            </p>
            {preview.approvers.length ? (
              <label className="grid min-w-0 gap-2">
                {t("approver")}
                <NativeSelect
                  name="approver"
                  className="w-full min-w-0"
                  required
                >
                  <NativeSelectOption value="">
                    {t("choose")}
                  </NativeSelectOption>
                  {preview.approvers.map((a) => (
                    <NativeSelectOption key={a.id} value={a.id}>
                      {a.name} ({a.id})
                    </NativeSelectOption>
                  ))}
                </NativeSelect>
              </label>
            ) : (
              <p role="alert">{t("none")}</p>
            )}
          </div>
        )}
        {error && (
          <p role="alert" className="text-destructive">
            {error}
          </p>
        )}
        <Button type="submit" disabled={!id || preview?.approvers.length === 0}>
          {t(preview ? "send" : "preview")}
        </Button>
      </fieldset>
    </form>
  )
}
