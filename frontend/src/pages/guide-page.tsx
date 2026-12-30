import {
  CalendarDays,
  Camera,
  ChevronDown,
  Clock3,
  FileClock,
  FilePlus2,
  FolderKanban,
  Inbox,
  ListTree,
  UserCheck,
  UserRound,
} from "lucide-react"
import { Fragment, useState } from "react"
import { useTranslation } from "react-i18next"
import { RoleIllustration } from "@/components/shared/role-illustration"
import { SiteHeader } from "@/components/shared/site-header"
import { useCurrentUser } from "@/features/auth"
import { cn } from "@/lib/utils"

const employeeTopics = [
  ["employee.punch", Camera],
  ["employee.requests", FilePlus2],
  ["employee.tracking", FileClock],
  ["employee.history", CalendarDays],
  ["employee.account", UserRound],
] as const

const managerTopics = [
  ["manager.approvals", Inbox],
  ["manager.activation", UserCheck],
  ["manager.attendance", Clock3],
  ["manager.projects", FolderKanban],
  ["manager.forms", ListTree],
] as const

const topicsByRole = { employee: employeeTopics, manager: managerTopics }

export function GuidePage() {
  const { t } = useTranslation("guide")
  // This page is public, so no layout has loaded the user yet after a reload.
  const role = useCurrentUser().user?.role
  const isManager = role === "MANAGER" || role === "ADMIN"

  return (
    <main className="site-page md:gap-2 md:py-2">
      <title>{`${t("title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <h1 className="sr-only">{t("title")}</h1>
      <RoleGuide role="employee" large={!isManager} />
      {isManager && <RoleGuide role="manager" />}
    </main>
  )
}

/**
 * On phones the steps open below the pressed feature. On wider screens the features form one row and the steps
 * fill the rest of the section.
 */
function RoleGuide({
  role,
  large,
}: {
  role: keyof typeof topicsByRole
  large?: boolean
}) {
  const { t } = useTranslation("guide")
  const topics = topicsByRole[role]
  const [selected, setSelected] = useState<(typeof topics)[number][0]>(
    topics[0][0]
  )
  const panelId = role + "-topic"

  return (
    <section
      aria-labelledby={role}
      className={cn(
        "border bg-card text-card-foreground md:grid md:flex-1 md:grid-cols-6 md:grid-rows-[1fr_minmax(auto,2fr)]",
        large && "2xl:grid-rows-[2fr_minmax(auto,3fr)]"
      )}
    >
      <div className="flex items-center gap-3 bg-muted px-4 py-2 md:flex-col md:justify-center md:gap-0 md:px-2 md:py-1">
        <RoleIllustration
          role={role}
          className={cn("h-16 shrink-0 md:h-[6vh]", large && "md:h-[16vh]")}
        />
        <h2 id={role} className="font-semibold">
          {t(`${role}.title`)}
        </h2>
      </div>
      {topics.map(([topic, Icon]) => {
        const open = topic === selected
        return (
          <Fragment key={topic}>
            <button
              type="button"
              aria-expanded={open}
              aria-controls={open ? panelId : undefined}
              className={cn(
                "flex min-h-13 w-full cursor-pointer items-center gap-3 border-t px-4 text-left font-medium outline-none focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:ring-inset md:flex-col md:justify-center md:gap-2 md:border-t-0 md:border-l md:px-2 md:text-center md:text-sm",
                large && "md:gap-3 md:text-base",
                open ? "bg-primary text-primary-foreground" : "hover:bg-muted"
              )}
              onClick={() => setSelected(topic)}
            >
              <Icon
                aria-hidden
                className={cn(
                  "size-5 shrink-0 md:size-6",
                  large && "md:size-8"
                )}
              />
              {t(`${topic}.title`)}
              <ChevronDown
                aria-hidden
                className={cn("ml-auto size-5 md:hidden", open && "rotate-180")}
              />
            </button>
            {open && (
              <div
                id={panelId}
                className={cn(
                  "flex flex-col gap-3 p-4 md:order-last md:col-span-full md:gap-2 md:border-t md:px-4 md:py-2",
                  large && "md:gap-4 md:p-4 2xl:p-6"
                )}
              >
                <div className="flex flex-wrap items-baseline justify-between gap-x-6">
                  <h3
                    className={cn(
                      "font-semibold max-md:sr-only",
                      large && "md:text-xl"
                    )}
                  >
                    {t(`${topic}.title`)}
                  </h3>
                  <p className={cn("text-sm", large && "md:text-base")}>
                    <span className="text-muted-foreground">
                      {t("where")}:{" "}
                    </span>
                    <span className="font-medium">{t(`${topic}.where`)}</span>
                  </p>
                </div>
                <ol
                  className={cn(
                    "grid flex-1 gap-3 text-sm leading-6 md:grid-cols-4 md:leading-5 2xl:text-base 2xl:leading-6",
                    large &&
                      "md:gap-5 md:text-base md:leading-7 2xl:text-lg 2xl:leading-8"
                  )}
                >
                  {t(`${topic}.steps`, { returnObjects: true }).map(
                    (step, index) => (
                      <li
                        key={step}
                        className={cn(
                          "flex gap-3 md:items-center md:border md:p-2 2xl:px-4",
                          large &&
                            "md:flex-col md:items-start md:gap-3 md:p-4 2xl:p-6"
                        )}
                      >
                        <span
                          aria-hidden
                          className={cn(
                            "grid size-7 shrink-0 place-items-center bg-primary text-sm font-semibold text-primary-foreground tabular-nums",
                            large && "md:size-10 md:text-lg"
                          )}
                        >
                          {index + 1}
                        </span>
                        <p>{step}</p>
                      </li>
                    )
                  )}
                </ol>
                <p
                  className={cn(
                    "border-l-2 border-primary pl-3 text-sm leading-5 text-muted-foreground",
                    large && "md:text-base"
                  )}
                >
                  <span className="font-medium text-foreground">
                    {t("note")}:{" "}
                  </span>
                  {t(`${topic}.note`)}
                </p>
              </div>
            )}
          </Fragment>
        )
      })}
    </section>
  )
}
