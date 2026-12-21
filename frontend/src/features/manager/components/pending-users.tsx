import { useWorkingDays } from "@/lib/use-working-days"
import { useState, type ReactNode } from "react"
import {
  Check,
  X,
  Contact,
  BriefcaseBusiness,
  FolderKanban,
  Clock3,
  type LucideIcon,
} from "lucide-react"
import { format } from "date-fns"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { isAxiosError } from "@/lib/axios"
import { usePendingUsers, useReviewUser } from "../api/pending-users"

function DetailGroup({
  icon: Icon,
  title,
  children,
}: {
  icon: LucideIcon
  title: string
  children: ReactNode
}) {
  return (
    <section className="min-w-0 bg-card p-5 sm:p-6">
      <h3 className="mb-4 flex items-center gap-2 text-sm font-semibold">
        <Icon aria-hidden className="size-4 text-muted-foreground" />
        {title}
      </h3>
      <dl className="grid gap-3.5">{children}</dl>
    </section>
  )
}

function Detail({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="min-w-0 space-y-1">
      <dt className="text-xs text-muted-foreground">{label}</dt>
      <dd className="text-sm leading-5 font-medium">{children}</dd>
    </div>
  )
}

function timeRange(start: string | null, end: string | null) {
  return start && end ? start.slice(0, 5) + " – " + end.slice(0, 5) : "—"
}

export function PendingUsers({ managerId }: { managerId: string }) {
  const { t } = useTranslation("common", { keyPrefix: "manager.review" })
  const { formatDays, label: daysLabel } = useWorkingDays()
  const users = usePendingUsers(managerId)
  const review = useReviewUser()
  const [decision, setDecision] = useState<{
    id: string
    action: "activate" | "reject"
  } | null>(null)

  function confirm() {
    if (!decision || review.isPending) return
    review.mutate(decision, {
      onSuccess: () =>
        toast.success(
          t(decision.action === "activate" ? "activated" : "rejected")
        ),
      onError: (error) => {
        const status = isAxiosError(error) && error.response?.status
        toast.error(
          t(
            status === 409 ? "duplicate" : status === 404 ? "missing" : "failed"
          )
        )
      },
      onSettled: () => setDecision(null),
    })
  }

  if (users.isPending) return <p role="status">{t("loading")}</p>
  if (users.isError)
    return (
      <div role="alert" className="space-y-3">
        <p>{t("loadFailed")}</p>
        <Button
          variant="outline"
          disabled={users.isFetching}
          onClick={() => users.refetch()}
        >
          {t("retry")}
        </Button>
      </div>
    )
  if (!users.data.length)
    return (
      <p role="status" className="py-8 text-center text-muted-foreground">
        {t("empty")}
      </p>
    )

  return (
    <section className="grid min-w-0 grid-cols-1 gap-6">
      {users.data.map(
        ({
          id,
          personal,
          position,
          manager,
          project,
          shift,
          work,
          createdAt,
        }) => (
          <article
            key={id}
            className="min-w-0 overflow-hidden rounded-xl border bg-card wrap-anywhere text-card-foreground shadow-sm"
          >
            <header className="flex flex-wrap items-center justify-between gap-3 px-5 py-5 sm:px-6">
              <div className="min-w-0 space-y-1.5">
                <h2 className="text-xl font-semibold tracking-tight">
                  {personal.fullName}
                </h2>
                <div className="flex flex-wrap items-center gap-2 text-sm">
                  <span className="text-muted-foreground">{position.name}</span>
                  {position.level != null && (
                    <span className="inline-flex shrink-0 rounded-full bg-primary px-2.5 py-0.5 text-xs font-semibold text-primary-foreground">
                      {t("level", { level: position.level })}
                    </span>
                  )}
                </div>
              </div>
              <div className="text-xs text-muted-foreground sm:text-right">
                {t("registered")}{" "}
                <time
                  className="inline-block tabular-nums sm:mt-1 sm:block"
                  dateTime={createdAt}
                >
                  {format(new Date(createdAt), "HH:mm dd/MM/yyyy")}
                </time>
              </div>
            </header>
            <div className="grid grid-cols-1 gap-px border-y bg-border sm:grid-cols-2 xl:grid-cols-4">
              <DetailGroup icon={Contact} title={t("personal")}>
                <Detail label={t("email")}>{personal.email}</Detail>
                <Detail label={t("phone")}>
                  {personal.phoneNumber || "—"}
                </Detail>
                <Detail label={t("citizenId")}>{personal.citizenId}</Detail>
              </DetailGroup>
              <DetailGroup icon={BriefcaseBusiness} title={t("assignment")}>
                <Detail label={t("position")}>{position.name}</Detail>
                <Detail label={t("role")}>{t(`roles.${work.role}`)}</Detail>
                <Detail label={t("workMode")}>
                  {t(work.mode === "FIELD" ? "field" : "office")}
                </Detail>
                <Detail label={t("manager")}>
                  {manager.fullName}
                  {manager.id && (
                    <span className="mt-1 block font-mono text-xs font-normal text-muted-foreground">
                      ID: {manager.id}
                    </span>
                  )}
                </Detail>
              </DetailGroup>
              <DetailGroup icon={FolderKanban} title={t("project")}>
                <Detail label={t("projectName")}>{project.name}</Detail>
                <Detail label={t("location")}>{project.location || "—"}</Detail>
                <Detail label={t("duration")}>
                  {project.startDate
                    ? project.startDate.split("-").reverse().join("/") +
                      " – " +
                      (project.endDate
                        ? project.endDate.split("-").reverse().join("/")
                        : t("noEndDate"))
                    : "—"}
                </Detail>
              </DetailGroup>
              <DetailGroup icon={Clock3} title={t("shift")}>
                <Detail label={t("shiftName")}>{shift.name}</Detail>
                {shift.workingDays?.length ? (
                  <Detail label={daysLabel}>
                    {formatDays(shift.workingDays)}
                  </Detail>
                ) : null}
                <Detail label={t("hours")}>
                  {timeRange(shift.startTime, shift.endTime)}
                </Detail>
                {shift.breakStartTime && shift.breakEndTime && (
                  <Detail label={t("break")}>
                    {timeRange(shift.breakStartTime, shift.breakEndTime)}
                  </Detail>
                )}
                <Detail label={t("attendance")}>
                  {t(work.isAttendanceRequired ? "required" : "optional")}
                </Detail>
              </DetailGroup>
            </div>
            <footer className="bg-muted/30 p-4 sm:px-6">
              {decision?.id === id ? (
                <div className="space-y-3">
                  <p role="alert" className="text-sm">
                    {t(
                      decision.action === "activate"
                        ? "confirmActivation"
                        : "confirmRejection",
                      { name: personal.fullName }
                    )}
                  </p>
                  <div className="grid grid-cols-2 gap-3 sm:ml-auto sm:w-80">
                    <Button
                      variant="outline"
                      className="h-10"
                      disabled={review.isPending}
                      onClick={() => setDecision(null)}
                    >
                      {t("cancel")}
                    </Button>
                    <Button
                      className="h-10"
                      variant={
                        decision.action === "reject" ? "destructive" : "default"
                      }
                      disabled={review.isPending}
                      onClick={confirm}
                    >
                      {t("confirm")}
                    </Button>
                  </div>
                </div>
              ) : (
                <div className="grid grid-cols-2 gap-3 sm:ml-auto sm:w-80">
                  <Button
                    variant="outline"
                    className="h-10 text-destructive"
                    disabled={review.isPending}
                    onClick={() => setDecision({ id, action: "reject" })}
                  >
                    <X />
                    {t("reject")}
                  </Button>
                  <Button
                    className="h-10"
                    disabled={review.isPending}
                    onClick={() => setDecision({ id, action: "activate" })}
                  >
                    <Check />
                    {t("activate")}
                  </Button>
                </div>
              )}
            </footer>
          </article>
        )
      )}
    </section>
  )
}
