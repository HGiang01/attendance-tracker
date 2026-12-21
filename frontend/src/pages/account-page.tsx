import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { AccountProfile, useUserStore } from "@/features/auth"

export function AccountPage() {
  const { t } = useTranslation("common")
  const user = useUserStore((state) => state.user)

  return (
    <main className="site-page">
      <title>{t("account")} | DiG Trần Vương</title>
      <SiteHeader />
      {user && <AccountProfile key={user.id} user={user} />}
    </main>
  )
}
