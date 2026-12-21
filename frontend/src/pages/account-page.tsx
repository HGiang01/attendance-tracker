import { Suspense } from "react"
import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { AccountProfile, useUserStore } from "@/features/auth"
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
          schedule={
            user.isAttendanceRequired && <AttendanceCalendar userId={user.id} />
          }
          summary={
            user.isAttendanceRequired && (
              <Suspense
                fallback={
                  <p role="status">
                    {t("calendar.loading", { ns: "attendance" })}
                  </p>
                }
              >
                <AttendanceMonthSummary userId={user.id} />
              </Suspense>
            )
          }
        />
      )}
    </main>
  )
}
