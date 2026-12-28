import { ShieldCheck } from "lucide-react"
import { useTranslation } from "react-i18next"
import { ConfirmDialog } from "@/components/shared/confirm-dialog"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { useConsents, useWithdrawConsent } from "../api/consents"
import { PrivacyLink } from "./privacy-link"

function formatTime(value: string) {
  return new Date(value).toLocaleString("vi-VN", {
    timeZone: "Asia/Ho_Chi_Minh",
    dateStyle: "short",
    timeStyle: "short",
  })
}

export function ConsentHistory({ userId }: { userId: string }) {
  const { t } = useTranslation("consent")
  const { data, isPending, refetch } = useConsents(userId)
  const withdraw = useWithdrawConsent(userId)
  const canWithdraw = data?.some(
    (item) => item.purpose === "LOCATION_PHOTO" && !item.withdrawnAt
  )

  return (
    <section className="min-w-0 border bg-card px-4 pb-4 sm:px-6">
      <h3 className="flex items-center gap-2 border-b py-4 font-semibold">
        <ShieldCheck aria-hidden className="size-5 text-sidebar-primary" />
        {t("history.title")}
      </h3>
      {data ? (
        <ul className="divide-y">
          {!data.length && <li className="py-4">{t("history.empty")}</li>}
          {data.map((item) => (
            <li
              key={item.id}
              className="grid gap-1 py-3 sm:grid-cols-2 sm:items-center sm:gap-4 sm:py-4"
            >
              <span className="font-medium wrap-anywhere">
                {t(`history.${item.purpose}`)}
                <span className="block text-sm font-normal text-muted-foreground">
                  {t("history.version", { version: item.version })}
                </span>
              </span>
              <span className="text-sm tabular-nums">
                {t("history.granted", { time: formatTime(item.grantedAt) })}
                {item.withdrawnAt && (
                  <span className="block text-muted-foreground">
                    {t("history.withdrawn", {
                      time: formatTime(item.withdrawnAt),
                    })}
                  </span>
                )}
              </span>
            </li>
          ))}
        </ul>
      ) : isPending ? (
        <p role="status" className="py-4">
          {t("loading")}
        </p>
      ) : (
        <div className="flex flex-wrap items-center gap-3 py-4">
          <p role="alert">{t("loadError")}</p>
          <Button className="h-10" onClick={() => void refetch()}>
            {t("retry")}
          </Button>
        </div>
      )}
      <p className="border-t pt-4 text-sm text-muted-foreground">
        {t("history.kept")} <PrivacyLink />
      </p>
      {canWithdraw && (
        <ConfirmDialog
          trigger={
            <Button
              variant="outline"
              className="mt-4 h-10"
              disabled={withdraw.isPending}
            >
              {t("history.withdraw")}
            </Button>
          }
          title={t("history.withdraw")}
          description={t("history.withdrawText")}
          destructive
          onConfirm={() =>
            withdraw.mutate(undefined, {
              onSuccess: () => toast.success(t("history.withdrawSuccess")),
            })
          }
        />
      )}
    </section>
  )
}
