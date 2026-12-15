import { Bell, Clock3, FolderKanban, GitBranch, Inbox } from "lucide-react"
import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"

const tools = [
  { key: "manager.attendance", icon: Clock3 },
  { key: "manager.requests", icon: Inbox },
  { key: "manager.workflows", icon: GitBranch },
  { key: "manager.projects", icon: FolderKanban },
] as const

export function ManagerPortalPage() {
  const { t } = useTranslation("common")

  function showComingSoon() {
    toast.info(t("comingSoon"))
  }

  return (
    <main className="flex min-h-dvh flex-col gap-3 p-3 sm:gap-5 sm:p-5">
      <title>{`${t("manager.title")} | DiG Trần Vương`}</title>
      <SiteHeader
        subtitle={t("manager.title")}
        actions={
          <Button
            variant="outline"
            size="icon"
            aria-label={t("notifications")}
            title={t("notifications")}
            onClick={showComingSoon}
          >
            <Bell />
          </Button>
        }
      />
      <section
        aria-label={t("manager.title")}
        className="grid flex-1 grid-cols-2 grid-rows-2 gap-3 sm:gap-5"
      >
        {tools.map(({ key, icon: Icon }) => (
          <Button
            key={key}
            variant="outline"
            className="h-auto flex-col gap-4 px-2 py-3 whitespace-normal sm:gap-6"
            onClick={showComingSoon}
          >
            <span className="grid size-12 shrink-0 place-items-center bg-primary text-primary-foreground sm:size-16">
              <Icon aria-hidden className="size-6 sm:size-8" />
            </span>
            <span className="text-base font-semibold text-balance sm:text-xl">
              {t(key)}
            </span>
          </Button>
        ))}
      </section>
    </main>
  )
}
