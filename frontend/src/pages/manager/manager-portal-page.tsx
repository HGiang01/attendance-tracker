import { useCachedApprovalCount } from "@/features/request"
import { Clock3, FolderKanban, GitBranch, Inbox, ListTree } from "lucide-react"
import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { Button } from "@/components/ui/button"
import { useUserStore } from "@/features/auth"
import { ManagerNotifications } from "@/features/manager"
import { useNavigate } from "react-router"

const tools = [
  { key: "manager.attendance", icon: Clock3, path: "/manager/attendance" },
  { key: "manager.requests", icon: Inbox, path: "/manager/requests" },
  { key: "manager.workflows", icon: GitBranch, path: "/manager/workflows" },
  { key: "manager.projects", icon: FolderKanban, path: "/manager/projects" },
  {
    key: "manager.requestTypes",
    icon: ListTree,
    path: "/manager/forms",
  },
] as const

export function ManagerPortalPage() {
  const managerId = useUserStore((state) => state.user?.id ?? "")
  const requestTotal = useCachedApprovalCount(managerId)
  const canConfigure = useUserStore((state) => state.user?.positionLevel === 2)
  const navigate = useNavigate()
  const { t } = useTranslation("common")

  return (
    <main className="site-page">
      <title>{`${t("manager.title")} | DiG Trần Vương`}</title>
      <SiteHeader subtitle={t("manager.title")} />
      <section
        aria-label={t("manager.title")}
        className="grid auto-rows-fr grid-cols-2 gap-3 pt-1 sm:gap-5 sm:pt-0"
      >
        {tools
          .filter(({ key }) => canConfigure || key !== "manager.workflows")
          .map(({ key, icon: Icon, path }) => (
            <Button
              key={key}
              variant="outline"
              className="h-auto min-h-36 flex-col justify-start gap-3 rounded-none bg-card px-2 pt-7 pb-4 whitespace-normal last:odd:col-span-2 hover:border-primary sm:min-h-44 sm:gap-4 sm:pt-9 dark:bg-card"
              onClick={() => navigate(path)}
            >
              <span className="grid size-11 shrink-0 place-items-center bg-primary text-primary-foreground sm:size-14">
                <Icon aria-hidden className="size-5 sm:size-7" />
              </span>
              <span className="w-full text-center text-sm leading-5 font-semibold text-balance min-[400px]:text-base sm:text-lg">
                {t(key)}
              </span>
            </Button>
          ))}
      </section>
      <ManagerNotifications managerId={managerId} requestTotal={requestTotal} />
    </main>
  )
}
