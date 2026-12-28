import type { ReactNode } from "react"
import { LoaderCircle } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { useConsents, type ConsentPurpose } from "../api/consents"

// Children stay unmounted until the consent is confirmed, so they cannot collect anything.
export function ConsentGate({
  userId,
  purpose,
  prompt,
  children,
}: {
  userId: string
  purpose: ConsentPurpose
  prompt: ReactNode
  children: ReactNode
}) {
  const { t } = useTranslation("consent")
  const { data, isPending, isFetching, refetch } = useConsents(userId)

  if (data) {
    const agreed = data.some((item) => item.purpose === purpose && item.active)
    return agreed ? children : prompt
  }
  if (isPending)
    return (
      <div
        role="status"
        className="grid min-h-[60dvh] flex-1 place-items-center"
      >
        <LoaderCircle
          className="animate-spin text-muted-foreground"
          aria-label={t("loading")}
        />
      </div>
    )
  return (
    <section className="flex min-h-[60dvh] flex-1 flex-col items-center justify-center gap-3 p-6 text-center text-sm">
      <p role="alert">{t("loadError")}</p>
      <Button
        className="h-10"
        disabled={isFetching}
        onClick={() => void refetch()}
      >
        {t("retry")}
      </Button>
    </section>
  )
}
