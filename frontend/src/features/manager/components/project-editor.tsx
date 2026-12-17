import { useState } from "react"
import { addDays, format, parseISO } from "date-fns"
import { useTranslation } from "react-i18next"
import { Link, useNavigate } from "react-router"
import { useMutation, useQueryClient } from "@tanstack/react-query"
import { DatePicker } from "@/components/shared/date-picker"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import {
  projectError,
  updateProject,
  useEditableProject,
} from "../api/manage-project"
import type { ProjectDetails } from "../api/get-projects"
import { ProjectForm } from "./project-form"

export function ProjectEditor({ id }: { id: string }) {
  const { t } = useTranslation("common")
  const { data, isPending, error } = useEditableProject(id)
  if (isPending)
    return (
      <p role="status" className="py-6">
        {t("manager.list.loading")}
      </p>
    )
  if (error)
    return (
      <p role="alert" className="py-6">
        {t(`manager.edit.${projectError(error)}`)}
      </p>
    )
  if (!data.hasAttendance) return <ProjectForm initial={data.project} />
  return <ExtendProject project={data.project} />
}

function ExtendProject({ project }: { project: ProjectDetails }) {
  const { t } = useTranslation("common", { keyPrefix: "manager.edit" })
  const [end, setEnd] = useState<Date>()
  const navigate = useNavigate()
  const client = useQueryClient()
  const save = useMutation({
    mutationFn: (endDate: string) => {
      const { id, name, location, startDate, shifts } = project
      return updateProject(id, { name, location, startDate, shifts, endDate })
    },
    retry: false,
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: ["projects"] })
      toast.success(t("saved"))
      void navigate("/manager/projects", { replace: true })
    },
  })
  const current = project.endDate ? parseISO(project.endDate) : null
  return (
    <section className="mx-auto mt-5 grid max-h-full w-full max-w-lg gap-4 overflow-y-auto border bg-card p-5">
      <h2 className="text-lg font-semibold wrap-anywhere">{project.name}</h2>
      <p className="text-sm text-muted-foreground">
        {current
          ? t("extendHint", { date: format(current, "dd/MM/yyyy") })
          : t("openEnded")}
      </p>
      {current && (
        <DatePicker
          label={t("newEnd")}
          name="end"
          min={addDays(current, 1)}
          required
          value={end}
          onChange={setEnd}
        />
      )}
      {save.isError && <p role="alert">{t(projectError(save.error))}</p>}
      <div className="flex justify-end gap-2">
        <Button
          variant="outline"
          nativeButton={false}
          render={<Link to="/manager/projects" />}
        >
          {t("cancel")}
        </Button>
        {current && (
          <Button
            disabled={!end || save.isPending}
            onClick={() => end && save.mutate(format(end, "yyyy-MM-dd"))}
          >
            {t("extend")}
          </Button>
        )}
      </div>
    </section>
  )
}
