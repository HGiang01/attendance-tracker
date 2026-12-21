import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { OfficeAttendance } from "@/features/attendance"
import { useUserStore } from "@/features/auth"

export function AttendancePage() {
  const { t } = useTranslation("attendance")
  const userId = useUserStore((state) => state.user?.id)
  if (!userId) return null
  return (
    <main className="site-page h-dvh">
      <title>{t("title")}</title>
      <SiteHeader subtitle={t("title")} />
      <div className="employee-content flex min-h-0 flex-1 flex-col gap-4 lg:gap-5">
        <OfficeAttendance key={userId} userId={userId} />
      </div>
    </main>
  )
}
