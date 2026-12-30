import { ChevronLeft, ChevronRight } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"

export function Pagination({
  page,
  total,
  pageSize,
  onChange,
}: {
  page: number
  total: number
  pageSize: number
  onChange: (page: number) => void
}) {
  const { t } = useTranslation("admin")
  const pages = Math.max(1, Math.ceil(total / pageSize))
  return (
    <nav
      aria-label={t("pages")}
      className="flex items-center justify-center gap-3 text-sm tabular-nums"
    >
      <Button
        variant="outline"
        className="size-10"
        aria-label={t("previousPage")}
        disabled={page === 0}
        onClick={() => onChange(page - 1)}
      >
        <ChevronLeft />
      </Button>
      {t("pageOf", { page: page + 1, pages })}
      <Button
        variant="outline"
        className="size-10"
        aria-label={t("nextPage")}
        disabled={page + 1 >= pages}
        onClick={() => onChange(page + 1)}
      >
        <ChevronRight />
      </Button>
    </nav>
  )
}
