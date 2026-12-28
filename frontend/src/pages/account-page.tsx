import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { AccountProfile, useUserStore } from "@/features/auth"
import { ConsentHistory } from "@/features/consent"
import {
  AttendanceCalendar,
  AttendanceMonthSummary,
} from "@/features/attendance"

export function AccountPage() {
  const { t } = useTranslation("common")
  const user = useUserStore((state) => state.user)

  return (
    <main className="site-page">
      <title>{t("account")} | DiG Trần Vương</title>
      <SiteHeader />
      {user && (
        <AccountProfile
          key={user.id}
          user={user}
          consents={<ConsentHistory userId={user.id} />}
          schedule={
            user.isAttendanceRequired && <AttendanceCalendar userId={user.id} />
          }
          summary={
            user.isAttendanceRequired && (
              <AttendanceMonthSummary userId={user.id} />
            )
          }
        />
      )}
    </main>
  )
}
