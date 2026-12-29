import { Tabs } from "@base-ui/react/tabs"
import {
  BriefcaseBusiness,
  ChartColumn,
  CalendarDays,
  ContactRound,
  Eye,
  EyeOff,
  KeyRound,
  UserRound,
} from "lucide-react"
import { useState, type ReactNode } from "react"
import { useTranslation } from "react-i18next"
import { Link } from "react-router"
import { Button } from "@/components/ui/button"
import type { User } from "../user-store"

function Detail({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="grid gap-1 py-3 sm:grid-cols-[2fr_3fr] sm:items-center sm:gap-4 sm:py-4">
      <dt className="text-sm text-muted-foreground">{label}</dt>
      <dd className="min-w-0 font-medium wrap-anywhere">{children || "—"}</dd>
    </div>
  )
}

export function AccountProfile({
  user,
  privacyNotice,
  schedule,
  summary,
}: {
  user: User
  privacyNotice: ReactNode
  schedule: ReactNode
  summary: ReactNode
}) {
  const { t, i18n } = useTranslation("common")
  const [showId, setShowId] = useState(false)
  const initials = user.fullName
    .trim()
    .split(/\s+/)
    .slice(-2)
    .map((part) => part[0])
    .join("")
    .toUpperCase()
  const created = new Date(user.createdAt)
  const tabStyle =
    "flex items-center justify-center gap-2 border-b-2 border-transparent px-2 py-3 text-sm font-semibold text-muted-foreground focus-visible:outline-ring data-active:border-primary data-active:text-foreground sm:px-5 sm:text-base"

  return (
    <div className="employee-content">
      <h1 className="mb-4 text-xl font-bold sm:text-2xl">{t("account")}</h1>
      <div className="flex flex-wrap items-center gap-4 border bg-card p-4 sm:gap-5 sm:p-6">
        <span
          aria-hidden
          className="grid size-14 shrink-0 place-items-center bg-primary text-xl font-bold text-primary-foreground sm:size-18 sm:text-2xl"
        >
          {initials}
        </span>
        <div className="min-w-0 flex-1 space-y-1">
          <h2 className="text-lg font-semibold wrap-anywhere sm:text-2xl">
            {user.fullName}
          </h2>
          <p className="text-sm wrap-anywhere text-muted-foreground sm:text-base">
            {user.positionName || "—"}
          </p>
        </div>
        {/* Account actions share one row. On phones they split its width evenly. */}
        <div className="grid w-full auto-cols-fr grid-flow-col gap-2 sm:w-auto">
          <Button
            variant="outline"
            className="h-10"
            nativeButton={false}
            render={
              <Link to="/forgot-password" state={{ email: user.email }} />
            }
          >
            <KeyRound />
            {t("profile.changePassword")}
          </Button>
        </div>
      </div>
      <Tabs.Root defaultValue="personal" className="mt-3">
        <Tabs.List
          aria-label={t("account")}
          className="flex border-b [&>button]:min-w-0 max-sm:[&>button]:flex-1 max-sm:[&>button]:px-1"
        >
          <Tabs.Tab value="personal" className={tabStyle}>
            <UserRound aria-hidden className="hidden size-4 sm:block" />
            {t("profile.personal")}
          </Tabs.Tab>
          {schedule && (
            <Tabs.Tab value="daily" className={tabStyle}>
              <CalendarDays aria-hidden className="hidden size-4 sm:block" />
              {t("profile.daily")}
            </Tabs.Tab>
          )}
          {summary && (
            <Tabs.Tab value="attendance" className={tabStyle}>
              <ChartColumn aria-hidden className="hidden size-4 sm:block" />
              {t("profile.attendance")}
            </Tabs.Tab>
          )}
        </Tabs.List>
        <Tabs.Panel
          value="personal"
          className="mt-4 grid gap-4 lg:grid-cols-2 lg:gap-5"
        >
          <section className="min-w-0 border bg-card px-4 pb-1 sm:px-6">
            <h3 className="flex items-center gap-2 border-b py-4 font-semibold">
              <ContactRound
                aria-hidden
                className="size-5 text-sidebar-primary"
              />
              {t("profile.identity")}
            </h3>
            <dl className="divide-y">
              <Detail label={t("profile.fullName")}>{user.fullName}</Detail>
              <Detail label={t("manager.review.email")}>{user.email}</Detail>
              <Detail label={t("manager.review.phone")}>
                {user.phoneNumber}
              </Detail>
              <Detail label={t("manager.review.citizenId")}>
                {user.citizenId && (
                  <span className="flex items-center gap-2 tabular-nums">
                    {showId
                      ? user.citizenId
                      : user.citizenId.replace(/.(?=.{4})/g, "•")}
                    <Button
                      variant="ghost"
                      size="icon"
                      aria-label={t(
                        showId ? "profile.hideId" : "profile.showId"
                      )}
                      onClick={() => setShowId(!showId)}
                    >
                      {showId ? <EyeOff /> : <Eye />}
                    </Button>
                  </span>
                )}
              </Detail>
              <Detail label={t("profile.created")}>
                {!Number.isNaN(created.getTime()) &&
                  created.toLocaleDateString(i18n.language, {
                    timeZone: "Asia/Ho_Chi_Minh",
                    day: "2-digit",
                    month: "2-digit",
                    year: "numeric",
                  })}
              </Detail>
            </dl>
          </section>
          <section className="min-w-0 border bg-card px-4 pb-1 sm:px-6">
            <h3 className="flex items-center gap-2 border-b py-4 font-semibold">
              <BriefcaseBusiness
                aria-hidden
                className="size-5 text-sidebar-primary"
              />
              {t("profile.work")}
            </h3>
            <dl className="divide-y">
              <Detail label={t("profile.level")}>
                {user.positionLevel?.toString()}
              </Detail>
              <Detail label={t("manager.review.role")}>
                {t(`manager.review.roles.${user.role}`, {
                  defaultValue: user.role,
                })}
              </Detail>
              <Detail label={t("manager.review.manager")}>
                {user.managerName}
              </Detail>
              <Detail label={t("manager.review.workMode")}>
                {user.defaultWorkMode === "OFFICE"
                  ? t("manager.review.office")
                  : user.defaultWorkMode === "FIELD"
                    ? t("manager.review.field")
                    : user.defaultWorkMode}
              </Detail>
              <Detail label={t("manager.review.project")}>
                {user.projectName}
              </Detail>
              <Detail label={t("manager.review.shift")}>
                {user.shiftName}
              </Detail>
            </dl>
          </section>
          <div className="min-w-0 lg:col-span-2">{privacyNotice}</div>
        </Tabs.Panel>
        {schedule && (
          <Tabs.Panel value="daily" className="mt-4">
            {schedule}
          </Tabs.Panel>
        )}
        {summary && (
          <Tabs.Panel value="attendance" className="mt-4 min-w-0">
            {summary}
          </Tabs.Panel>
        )}
      </Tabs.Root>
    </div>
  )
}
