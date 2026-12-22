import { useTranslation } from "react-i18next"
import { useUserStore } from "@/features/auth"
import { AttendanceMonthOverview } from "@/features/attendance"
import { ManagerPageHeader } from "./manager-page-header"

export function ManagerAttendancePage() {
  const { t } = useTranslation("common")
  const user = useUserStore((state) => state.user)
  return (
    <main className="site-page pt-0 sm:pt-0">
      <title>{t("manager.attendance")} | DiG Trần Vương</title>
      <ManagerPageHeader title={t("manager.attendance")} />
      {user?.role === "MANAGER" && (
        <AttendanceMonthOverview managerId={user.id} />
      )}
    </main>
  )
}
