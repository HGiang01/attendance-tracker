import { useTranslation } from "react-i18next"
import { SiteHeader } from "@/components/shared/site-header"
import { OfficeAttendance } from "@/features/attendance"

export function AttendancePage({ userId }: { userId: string }) {
  const { t } = useTranslation("attendance")
  return (
    <main className="mx-auto flex h-dvh max-w-3xl flex-col gap-3 p-3 sm:gap-4 sm:p-5">
      <title>{t("title")}</title>
      <SiteHeader subtitle={t("title")} />
      <OfficeAttendance key={userId} userId={userId} />
    </main>
  )
}
