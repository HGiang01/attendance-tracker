import { useState, type ReactNode } from "react"
import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { useGrantConsent } from "../api/consents"
import { ConsentCard } from "./consent-card"
import { ConsentGate } from "./consent-gate"

type Props = {
  userId: string
  onLogout: () => Promise<void>
  children: ReactNode
}

function AccountPrompt({ userId, onLogout }: Omit<Props, "children">) {
  const { t } = useTranslation("consent")
  const grant = useGrantConsent(userId, "ACCOUNT")
  const [leaving, setLeaving] = useState(false)
  const busy = grant.isPending || leaving

  async function leave() {
    setLeaving(true)
    try {
      await onLogout()
    } catch {
      toast.error(t("account.logoutFailed"))
      setLeaving(false)
    }
  }

  return (
    <main className="site-page">
      <title>{`${t("account.title")} | DiG Trần Vương`}</title>
      <SiteHeader />
      <ConsentCard
        title={t("account.title")}
        subtitle={t("account.subtitle")}
        text={t("account.text")}
      >
        <Button variant="outline" disabled={busy} onClick={() => void leave()}>
          {t("account.logout")}
        </Button>
        <Button disabled={busy} onClick={() => grant.mutate()}>
          {t("agree")}
        </Button>
      </ConsentCard>
    </main>
  )
}

export function AccountConsent({ userId, onLogout, children }: Props) {
  return (
    <ConsentGate
      userId={userId}
      purpose="ACCOUNT"
      prompt={<AccountPrompt userId={userId} onLogout={onLogout} />}
    >
      {children}
    </ConsentGate>
  )
}
