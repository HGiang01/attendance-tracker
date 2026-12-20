import { useWorkingDays } from "@/lib/use-working-days"
import { weekdays } from "@/lib/working-days"
import { parseISO } from "date-fns"
import type { ProjectDetails } from "../api/get-projects"
import { projectError, updateProject } from "../api/manage-project"
import { useRef, useState, type SubmitEvent } from "react"
import { MapPin, Plus, Trash2 } from "lucide-react"
import { useTranslation } from "react-i18next"
import { useMutation, useQueryClient } from "@tanstack/react-query"
import {
  buildProjectRequest,
  createProject,
  createProjectErrorKey,
} from "../api/create-project"
import { Link, useNavigate } from "react-router"
import { DatePicker } from "@/components/shared/date-picker"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { toast } from "@/components/ui/sonner"

const panel = "grid gap-3 border bg-card mb-6 p-4 sm:gap-4 sm:p-6"
const label =
  "grid min-w-0 gap-1.5 text-sm font-semibold [&_input]:h-11 [&_input]:bg-muted [&_input]:text-sm [&_input]:font-normal [&_input]:scroll-mb-24"
const heading =
  "flex min-h-9 items-center text-sm font-semibold text-muted-foreground sm:text-base"
const times = ["from", "to", "pause", "resume"] as const

function FieldTitle({
  children,
  required = true,
}: {
  children: string
  required?: boolean
}) {
  return (
    <span>
      {children}
      {required && (
        <span aria-hidden className="text-destructive">
          {" "}
          *
        </span>
      )}
    </span>
  )
}

function shiftTime(
  shift: ProjectDetails["shifts"][number] | undefined,
  index: number
) {
  if (!shift) return ["07:30", "16:30", "11:30", "13:00"][index]
  const time = [
    shift.startTime,
    shift.endTime,
    shift.breakStartTime,
    shift.breakEndTime,
  ][index]
  return time?.replace(/^(\d{2}:\d{2}):00$/, "$1") ?? ""
}

export function ProjectForm({ initial }: { initial?: ProjectDetails }) {
  const { t: edit } = useTranslation("common", { keyPrefix: "manager.edit" })
  const client = useQueryClient()
  const { t } = useTranslation("common", { keyPrefix: "manager.create" })
  const [start, setStart] = useState(
    initial ? parseISO(initial.startDate) : undefined
  )
  const [end, setEnd] = useState(
    initial?.endDate ? parseISO(initial.endDate) : undefined
  )
  const { names: dayNames, shortNames, label: daysLabel } = useWorkingDays()
  const [shifts, setShifts] = useState(
    initial?.shifts.map((_, index) => index) ?? [0]
  )
  const nextId = useRef(shifts.length)

  const navigate = useNavigate()
  const { mutate, isPending } = useMutation({
    mutationFn: (request: ReturnType<typeof buildProjectRequest>) =>
      initial ? updateProject(initial.id, request) : createProject(request),
    retry: false,
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: ["projects"] })
      toast.success(initial ? edit("saved") : t("success"))
      void navigate("/manager/projects", { replace: true })
    },
    onError: (error) =>
      toast.error(
        initial ? edit(projectError(error)) : t(createProjectErrorKey(error))
      ),
  })

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (isPending) return
    const form = event.currentTarget
    if (!start) {
      form.querySelector<HTMLButtonElement>("#date-start")?.focus()
      toast.error(t("requiredDate", { field: t("start") }))
      return
    }
    const project = buildProjectRequest(
      new FormData(form),
      shifts,
      initial?.shifts
    )
    const names = new Set<string>()
    for (const [index, shift] of project.shifts.entries()) {
      const id = shifts[index]
      if (!shift.workingDays.length) {
        form
          .querySelector<HTMLInputElement>(
            'input[name="workingDays' + id + '"]'
          )
          ?.focus()
        toast.error(t("chooseDays", { number: index + 1 }))
        return
      }
      if (names.has(shift.name)) {
        form
          .querySelector<HTMLInputElement>('input[name="shift' + id + '"]')
          ?.focus()
        toast.error(t("duplicateShift"))
        return
      }
      names.add(shift.name)
      const {
        startTime: from,
        endTime: to,
        breakStartTime: pause,
        breakEndTime: resume,
      } = shift
      const validBreak =
        (!pause && !resume) ||
        (pause && resume && from <= pause && pause < resume && resume <= to)
      if (from >= to || !validBreak) {
        const input = form.elements.namedItem(
          (from >= to ? "to" : !resume ? "resume" : "pause") + id
        ) as HTMLInputElement
        input.focus()
        toast.error(t("shift", { number: index + 1 }) + " — " + t("invalid"))
        return
      }
    }
    mutate(project)
  }

  return (
    <form
      onSubmit={handleSubmit}
      aria-busy={isPending}
      className="mx-auto flex min-h-0 w-full max-w-6xl flex-1 flex-col"
    >
      <div className="grid min-h-0 flex-1 content-start items-start gap-5 overflow-y-auto overscroll-contain py-4 lg:grid-cols-2 lg:grid-rows-[1fr] lg:gap-8">
        <section className="grid min-w-0 gap-2">
          <h2 className={heading}>{t("info")}</h2>
          <div className={panel}>
            <label className={label}>
              <FieldTitle>{t("name")}</FieldTitle>
              <Input
                name="name"
                defaultValue={initial?.name}
                placeholder={t("example")}
                required
                pattern=".*\S.*"
              />
            </label>
            <label className={label}>
              <FieldTitle>{t("location")}</FieldTitle>
              <span className="relative">
                <MapPin
                  aria-hidden
                  className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
                />
                <Input
                  className="pl-9"
                  name="location"
                  defaultValue={initial?.location}
                  required
                  pattern=".*\S.*"
                  placeholder={t("address")}
                />
              </span>
            </label>
            <div className="grid gap-3 min-[390px]:grid-cols-2">
              <DatePicker
                label={t("start")}
                name="start"
                required
                value={start}
                onChange={(date) => {
                  setStart(date)
                  if (date && end && end < date) setEnd(undefined)
                }}
              />
              <DatePicker
                label={t("end")}
                name="end"
                min={start}
                value={end}
                onChange={setEnd}
                required={false}
              />
            </div>
          </div>
        </section>
        <section className="grid min-h-0 min-w-0 gap-2 lg:grid-rows-[auto_minmax(0,1fr)] lg:self-stretch">
          <div className="flex items-center justify-between gap-2">
            <h2 className={heading}>{t("shifts")}</h2>
            <Button
              type="button"
              variant="outline"
              className="h-9"
              data-add-shift=""
              onClick={() => setShifts([...shifts, nextId.current++])}
            >
              <Plus />
              {t("add")}
            </Button>
          </div>
          <div
            data-shift-list=""
            className="grid content-start gap-2 lg:overflow-y-auto lg:overscroll-contain"
          >
            {shifts.map((id, index) => (
              <section className={panel} key={id}>
                <div
                  className={
                    shifts.length === 1
                      ? "flex items-center justify-between border-b pb-2 lg:hidden"
                      : "flex items-center justify-between border-b pb-2"
                  }
                >
                  <h3 className="text-sm font-bold">
                    {t("shift", { number: index + 1 })}
                  </h3>
                  {shifts.length > 1 && (
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label={t("remove", { number: index + 1 })}
                      onClick={() =>
                        setShifts(shifts.filter((item) => item !== id))
                      }
                    >
                      <Trash2 />
                    </Button>
                  )}
                </div>
                <label className={label}>
                  <FieldTitle>{t("shiftName")}</FieldTitle>
                  <Input
                    name={"shift" + id}
                    defaultValue={initial?.shifts[id]?.name}
                    required
                    pattern=".*\S.*"
                    placeholder={t("morning")}
                    autoFocus={id > 0 && !initial?.shifts[id]}
                  />
                </label>
                <div className="grid grid-cols-2 gap-3 sm:gap-y-4">
                  {times.map((key, i) => (
                    <label key={key} className={label}>
                      <FieldTitle required={i < 2}>{t(key)}</FieldTitle>
                      <Input
                        name={key + id}
                        type="time"
                        step="any"
                        className="cursor-pointer font-sans"
                        onClick={(event) => {
                          const input = event.currentTarget
                          if (
                            typeof input.showPicker === "function" &&
                            !window.matchMedia("(pointer: coarse)").matches
                          ) {
                            input.showPicker()
                            event.preventDefault()
                          }
                        }}
                        required={i < 2}
                        defaultValue={shiftTime(initial?.shifts[id], i)}
                      />
                    </label>
                  ))}
                </div>
                <fieldset className="min-w-0">
                  <legend className="mb-1.5 text-sm font-semibold">
                    <FieldTitle>{daysLabel}</FieldTitle>
                  </legend>
                  <div className="grid grid-cols-7 gap-1">
                    {weekdays.map((day) => (
                      <label
                        key={day}
                        className="relative cursor-pointer"
                        title={dayNames[day - 1]}
                      >
                        <input
                          type="checkbox"
                          className="peer sr-only text-sm font-normal"
                          name={"workingDays" + id}
                          value={day}
                          aria-label={dayNames[day - 1]}
                          defaultChecked={
                            initial?.shifts[id]?.workingDays?.includes(day) ??
                            day <= 6
                          }
                        />
                        <span className="flex h-11 items-center justify-center rounded-md border text-xs font-semibold peer-checked:border-primary peer-checked:bg-primary peer-checked:text-primary-foreground peer-focus-visible:ring-2 peer-focus-visible:ring-ring sm:text-sm">
                          {shortNames[day - 1]}
                        </span>
                      </label>
                    ))}
                  </div>
                </fieldset>
              </section>
            ))}
          </div>
        </section>
      </div>
      <footer className="grid shrink-0 grid-cols-2 gap-3 border-t bg-background pt-3 pb-[max(0.75rem,env(safe-area-inset-bottom))] sm:flex sm:justify-end">
        <Button
          variant="secondary"
          nativeButton={false}
          render={<Link to="/manager/projects" />}
          className="h-12 text-base sm:w-44"
        >
          {t("cancel")}
        </Button>
        <Button
          disabled={isPending}
          type="submit"
          className="h-12 text-base sm:w-44"
        >
          {isPending ? t("saving") : initial ? edit("save") : t("save")}
        </Button>
      </footer>
    </form>
  )
}
