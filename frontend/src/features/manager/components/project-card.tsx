import { useWorkingDays } from "@/lib/use-working-days"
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

const projectDate = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Asia/Ho_Chi_Minh",
  dateStyle: "short",
})
const projectTime = new Intl.DateTimeFormat("en-GB", {
  timeZone: "Asia/Ho_Chi_Minh",
  timeStyle: "short",
  hourCycle: "h23",
})

function formatProjectTimestamp(value: string) {
  const date = new Date(value)
  return `${projectTime.format(date)} ${projectDate.format(date)}`
}

function dateLabel(value: string) {
  return value.split("-").reverse().join("/")
}

export function ProjectCard({ project, status, canManage }: Props) {
  const { t } = useTranslation("common")
  const { formatDays } = useWorkingDays()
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
      <div className="my-4 divide-y border bg-background/50 text-sm tabular-nums">
        <dl className="grid grid-cols-2 gap-2 p-3">
          <div>
            <dt className="text-muted-foreground">
              {t("manager.create.start")}
            </dt>
            <dd className="mt-1 font-semibold">
              {dateLabel(project.startDate)}
            </dd>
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
        <details className="group px-3">
          <summary className="flex min-h-11 cursor-pointer list-none items-center justify-between gap-2 [&::-webkit-details-marker]:hidden">
            <span className="text-muted-foreground">
              {t("manager.list.shifts", { count: project.shifts.length })}
            </span>
            <ChevronDown className="size-4 group-open:rotate-180" aria-hidden />
          </summary>
          <ul className="divide-y border-t">
            {project.shifts.map((shift) => (
              <li key={shift.id} className="py-3">
                <div className="flex flex-wrap justify-between gap-1">
                  <span className="font-semibold wrap-anywhere">
                    {shift.name}
                  </span>
                  <span>
                    {shift.startTime.slice(0, 5)} – {shift.endTime.slice(0, 5)}
                  </span>
                </div>
                <p className="mt-1 text-muted-foreground">
                  {formatDays(shift.workingDays)}
                </p>
                {shift.breakStartTime && shift.breakEndTime && (
                  <p className="mt-1 flex flex-wrap justify-between gap-1 text-muted-foreground">
                    {t("manager.list.break")}{" "}
                    <span>
                      {shift.breakStartTime.slice(0, 5)} –{" "}
                      {shift.breakEndTime.slice(0, 5)}
                    </span>
                  </p>
                )}
              </li>
            ))}
          </ul>
        </details>
        <dl className="grid grid-cols-[auto_1fr] items-baseline gap-x-3 gap-y-1 p-3">
          <dt className="text-muted-foreground">{t("manager.list.creator")}</dt>
          <dd className="font-semibold wrap-anywhere">
            {project.createdByFullName ?? t("manager.list.unknown")}
          </dd>
          {project.createdById && (
            <>
              <dt className="text-muted-foreground">
                {t("manager.list.creatorId")}
              </dt>
              <dd className="text-xs wrap-anywhere select-all">
                {project.createdById}
              </dd>
            </>
          )}
        </dl>
        {(project.createdAt || project.updatedAt) && (
          <dl className="grid grid-cols-2 gap-2 p-3">
            {(["createdAt", "updatedAt"] as const).map((field) => (
              <div key={field}>
                <dt className="text-muted-foreground">
                  {t(`manager.list.${field}`)}
                </dt>
                <dd className="mt-1 font-semibold">
                  {project[field]
                    ? formatProjectTimestamp(project[field])
                    : "—"}
                </dd>
              </div>
            ))}
          </dl>
        )}
      </div>
      {canManage && <ProjectActions id={project.id} name={project.name} />}
    </article>
  )
}
