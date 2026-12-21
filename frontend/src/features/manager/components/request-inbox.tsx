import { ArrowRight } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { useNavigate } from "react-router"
import { useRequestCategories } from "../request-categories"

export function RequestInbox({ managerId }: { managerId: string }) {
  const navigate = useNavigate()
  const { groups } = useRequestCategories(managerId)
  const { t } = useTranslation("common")
  return (
    <div className="flex grow flex-col gap-5">
      {groups.map(({ name, categories }) => {
        const total = categories.some(({ count }) => count === undefined)
          ? "—"
          : categories.reduce<number>((sum, item) => sum + (item.count ?? 0), 0)

        return (
          <section
            key={name}
            aria-labelledby={name}
            className="flex flex-col gap-3 lg:flex-1"
          >
            <div className="flex items-center justify-between gap-2">
              <h2 id={name} className="font-semibold sm:text-lg">
                {t(`manager.inbox.${name}`)}
              </h2>
              <span className="shrink-0 font-mono text-xs text-muted-foreground sm:text-sm">
                {t("manager.inbox.pending", { total })}
              </span>
            </div>
            <div
              className={`grid grow gap-3 sm:gap-5 ${name === "attendance" ? "md:grid-cols-2 lg:grid-cols-4" : "md:grid-cols-3"}`}
            >
              {categories.map(({ key, icon: Icon, count }) => (
                <Button
                  key={key}
                  value={key}
                  variant="outline"
                  className="group h-auto min-w-0 flex-col items-stretch justify-between gap-4 rounded-none bg-card p-4 text-left whitespace-normal hover:border-primary sm:p-5 md:min-h-56 lg:gap-6 dark:bg-card"
                  onClick={() =>
                    key === "activation"
                      ? navigate("?category=activation")
                      : toast.info(t("comingSoon"))
                  }
                >
                  <span className="flex items-start justify-between">
                    <span className="grid size-10 place-items-center bg-primary text-primary-foreground sm:size-12">
                      <Icon aria-hidden className="size-5 sm:size-6" />
                    </span>
                    <span className="min-w-8 bg-muted px-2 py-1 text-center font-mono font-semibold tabular-nums">
                      {count === undefined ? "—" : String(count).padStart(2, "0")}
                    </span>
                  </span>
                  <span className="grid gap-1">
                    <span className="text-base font-semibold sm:text-lg">
                      {t(`manager.inbox.${key}`)}
                    </span>
                    <span className="text-sm font-normal text-muted-foreground">
                      {t(`manager.inbox.descriptions.${key}`)}
                    </span>
                  </span>
                  <span className="flex items-center justify-between border-t pt-3 text-sm text-muted-foreground group-hover:text-foreground">
                    {t(count === 0 ? "manager.inbox.empty" : "manager.inbox.open")}
                    <ArrowRight aria-hidden className="size-4" />
                  </span>
                </Button>
              ))}
            </div>
          </section>
        )
      })}
    </div>
  )
}
