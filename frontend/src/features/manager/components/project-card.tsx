import { ProjectActions } from "./project-actions"
import { MapPin, ChevronDown } from "lucide-react"
import { useTranslation } from "react-i18next"
import { cn } from "@/lib/utils"
import type { Project } from "../api/get-projects"

type Props = {
  canManage: boolean
  project: Project
  status: "active" | "ended" | "upcoming"
}

function dateLabel(value: string) {
  return value.split("-").reverse().join("/")
}

export function ProjectCard({ project, status, canManage }: Props) {
  const { t } = useTranslation("common")
  return (
    <article className="min-w-0 border bg-card px-4 pt-4 text-card-foreground sm:px-5 sm:pt-5">
      <div className="flex items-start justify-between gap-3">
        <h3 className="min-w-0 text-lg leading-6 font-bold wrap-anywhere">
          {project.name}
        </h3>
        <span
          className={cn("shrink-0 px-2 py-1 text-xs font-semibold", {
            "bg-primary text-primary-foreground": status === "active",
            "border border-primary bg-background": status === "upcoming",
            "bg-muted text-muted-foreground": status === "ended",
          })}
        >
          {t(`manager.list.${status}`)}
        </span>
      </div>
      <p className="mt-1.5 flex items-start gap-1.5 text-sm wrap-anywhere text-muted-foreground">
        <MapPin aria-hidden className="mt-0.5 size-4 shrink-0" />
        {project.location}
      </p>
      <dl className="my-4 grid grid-cols-2 gap-2 border bg-background/50 p-3 text-sm tabular-nums">
        <div>
          <dt className="text-muted-foreground">{t("manager.create.start")}</dt>
          <dd className="mt-1 font-semibold">{dateLabel(project.startDate)}</dd>
        </div>
        <div>
          <dt className="text-muted-foreground">{t("manager.create.end")}</dt>
          <dd className="mt-1 font-semibold">
            {project.endDate
              ? dateLabel(project.endDate)
              : t("manager.list.open")}
          </dd>
        </div>
      </dl>
      <details className="group border-t text-sm">
        <summary className="flex min-h-12 cursor-pointer list-none items-center justify-between gap-2 [&::-webkit-details-marker]:hidden">
          <span className="text-muted-foreground">
            {t("manager.list.shifts", { count: project.shifts.length })}
          </span>
          <span className="flex items-center gap-1 font-semibold underline underline-offset-2">
            <span className="group-open:hidden">{t("manager.list.view")}</span>
            <span className="hidden group-open:inline">
              {t("manager.list.hide")}
            </span>
            <ChevronDown className="size-4 group-open:rotate-180" aria-hidden />
          </span>
        </summary>
        <ul className="divide-y border-t">
          {project.shifts.map((shift) => (
            <li key={shift.id} className="py-3 tabular-nums">
              <div className="flex flex-wrap justify-between gap-1">
                <strong className="wrap-anywhere">{shift.name}</strong>
                <span>
                  {shift.startTime.slice(0, 5)} – {shift.endTime.slice(0, 5)}
                </span>
              </div>
              {shift.breakStartTime && shift.breakEndTime && (
                <p className="mt-1 text-muted-foreground">
                  {t("manager.list.break")} {shift.breakStartTime.slice(0, 5)} –{" "}
                  {shift.breakEndTime.slice(0, 5)}
                </p>
              )}
            </li>
          ))}
        </ul>
      </details>
      <footer className="border-t py-3 text-sm text-muted-foreground">
        {t("manager.list.creator")}{" "}
        <span className="font-medium wrap-anywhere text-foreground">
          {project.createdByFullName ?? t("manager.list.unknown")}
        </span>
        {project.createdById && (
          <p className="mt-1 font-mono text-xs wrap-anywhere select-all">
            ID: {project.createdById}
          </p>
        )}
      </footer>
      {canManage && <ProjectActions id={project.id} name={project.name} />}
    </article>
  )
}
