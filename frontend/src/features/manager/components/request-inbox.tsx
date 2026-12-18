import { ChevronRight } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { useNavigate } from "react-router"
import { useRequestCategories } from "../request-categories"

export function RequestInbox({ managerId }: { managerId: string }) {
  const navigate = useNavigate()
  const { requestCategories, requestTotal } = useRequestCategories(managerId)
  const { t } = useTranslation("common")
  return (
    <section
      aria-labelledby="request-types"
      className="flex grow flex-col gap-3 sm:gap-5"
    >
      <div className="flex items-center justify-between gap-2">
        <h2 id="request-types" className="text-sm font-semibold sm:text-lg">
          {t("manager.inbox.choose")}
        </h2>
        <span className="flex items-center gap-2 text-xs text-muted-foreground sm:text-sm">
          {t("manager.inbox.total")}
          <span className="bg-primary px-2 py-1 font-mono font-semibold text-primary-foreground tabular-nums">
            {requestTotal}
          </span>
        </span>
      </div>
      <div className="grid max-h-[53rem] grow auto-rows-fr grid-cols-1 gap-2.5 sm:gap-3 lg:max-h-[36rem] lg:grid-cols-2 lg:gap-4">
        {requestCategories.map(({ key, icon: Icon, count }) => (
          <Button
            key={key}
            variant="outline"
            className="h-auto min-h-18 min-w-0 justify-start gap-3 rounded-none bg-card px-3 py-3 text-left whitespace-normal hover:border-primary sm:gap-4 sm:px-5 lg:min-h-28 lg:last:odd:col-span-2 dark:bg-card"
            onClick={() =>
              key === "activation"
                ? navigate("?category=activation")
                : toast.info(t("comingSoon"))
            }
          >
            <span className="grid size-10 shrink-0 place-items-center bg-primary text-primary-foreground sm:size-12">
              <Icon aria-hidden className="size-5 sm:size-6" />
            </span>
            <span className="min-w-0 flex-1 text-sm leading-5 font-semibold text-balance min-[390px]:text-base sm:text-lg">
              {t(`manager.inbox.${key}`)}
            </span>
            <span className="min-w-8 bg-muted px-1.5 py-1 text-center font-mono text-sm font-semibold tabular-nums">
              {count === undefined ? "—" : String(count).padStart(2, "0")}
            </span>
            <ChevronRight
              aria-hidden
              className="size-4 text-muted-foreground"
            />
          </Button>
        ))}
      </div>
    </section>
  )
}
