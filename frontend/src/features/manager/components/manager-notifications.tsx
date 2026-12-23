import { FileClock, UserPlus } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { cn } from "@/lib/utils"
import { useNavigate } from "react-router"
import { useQueryClient } from "@tanstack/react-query"
import { pendingCountKey } from "../api/pending-users"

export function ManagerNotifications({
  managerId,
  requestTotal,
}: {
  managerId: string
  requestTotal?: number
}) {
  const count = useQueryClient().getQueryData<number>(
    pendingCountKey(managerId)
  )
  const notifications = [
    {
      key: "requests",
      icon: FileClock,
      count: requestTotal ?? "—",
      highlighted: true,
    },
    {
      key: "accounts",
      icon: UserPlus,
      count: count ?? "—",
      highlighted: false,
    },
  ] as const
  const navigate = useNavigate()
  const { t } = useTranslation("common")

  function showComingSoon() {
    toast.info(t("comingSoon"))
  }

  return (
    <section
      aria-labelledby="manager-notifications"
      className="grid gap-2 lg:grid-cols-2 lg:gap-x-5 lg:gap-y-3"
    >
      <div className="col-span-full flex items-center justify-between text-sm font-medium text-muted-foreground lg:text-base">
        <h2 id="manager-notifications">{t("manager.notifications.title")}</h2>
        <Button
          variant="link"
          className="h-6 px-0 text-inherit underline lg:text-base"
          onClick={showComingSoon}
        >
          {t("manager.notifications.viewAll")}
        </Button>
      </div>
      {notifications.map(({ key, icon: Icon, count, highlighted }) => {
        const total =
          typeof count === "number" ? String(count).padStart(2, "0") : count

        return (
          <Button
            key={key}
            variant="outline"
            className="h-auto min-h-17 gap-2.5 rounded-none bg-card p-3 text-left whitespace-normal hover:border-primary lg:min-h-24 lg:gap-4 lg:px-6 lg:py-5 lg:text-base dark:bg-card"
            onClick={
              key === "requests"
                ? () => navigate("/manager/requests")
                : () => navigate("/manager/requests?category=activation")
            }
          >
            <Icon
              aria-hidden
              className="size-4 text-muted-foreground lg:size-7"
            />
            <span className="min-w-0 flex-1">
              <span className="flex items-center gap-1.5 font-semibold">
                {t(`manager.notifications.${key}.title`)}
                {typeof count === "number" && count > 0 && (
                  <span className="size-1.5 shrink-0 rounded-full bg-primary">
                    <span className="sr-only">
                      {t("manager.notifications.unread")}
                    </span>
                  </span>
                )}
              </span>
              <span className="block font-normal text-muted-foreground">
                {t(`manager.notifications.${key}.description`, { total })}
              </span>
            </span>
            <span
              className={cn(
                "shrink-0 border px-2 py-1 font-mono tabular-nums lg:px-3 lg:py-1.5",
                highlighted
                  ? "border-primary bg-primary text-primary-foreground"
                  : "bg-muted"
              )}
            >
              {total}
            </span>
          </Button>
        )
      })}
    </section>
  )
}
