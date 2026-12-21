import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { OfficeAttendance } from "@/features/attendance"
import { useUserStore } from "@/features/auth"

export function AttendancePage() {
  const { t } = useTranslation("attendance")
  const userId = useUserStore((state) => state.user?.id)
  if (!userId) return null
  return (
    <main className="mx-auto flex h-dvh max-w-3xl flex-col gap-3 p-3 sm:gap-4 sm:p-5">
      <title>{t("title")}</title>
      <SiteHeader subtitle={t("title")} />
      <OfficeAttendance key={userId} userId={userId} />
    </main>
  )
}
