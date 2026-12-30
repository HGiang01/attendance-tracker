import type { ReactNode } from "react"
import { useTranslation } from "react-i18next"
import { ManagerPageHeader } from "@/pages/manager/manager-page-header"

export function AdminToolPage({
  tool,
  children,
}: {
  tool: "users" | "positions" | "settings" | "storage" | "deletion" | "audit"
  children: ReactNode
}) {
  const { t } = useTranslation("admin")
  const title = t(`${tool}.title`)
  return (
    <main className="site-page pt-0 sm:pt-0">
      <title>{`${title} | DiG Trần Vương`}</title>
      <ManagerPageHeader title={title} backTo="/admin" />
      {children}
    </main>
  )
}
