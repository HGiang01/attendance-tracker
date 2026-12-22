import { addMonths, parseISO, startOfMonth } from "date-fns"
import { ChevronLeft, ChevronRight } from "lucide-react"
import { useState } from "react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"

export function useAttendanceMonthSelection() {
  return useState(() =>
    startOfMonth(
      parseISO(
        new Intl.DateTimeFormat("sv-SE", {
          timeZone: "Asia/Ho_Chi_Minh",
        }).format(new Date())
      )
    )
  )
}

export function AttendanceMonthPicker({
  month,
  onChange,
}: {
  month: Date
  onChange: (month: Date) => void
}) {
  const { t, i18n } = useTranslation("attendance")
  return (
    <div className="flex items-center gap-2">
      <Button
        variant="outline"
        size="icon"
        aria-label={t("summary.previous")}
        onClick={() => onChange(addMonths(month, -1))}
      >
        <ChevronLeft />
      </Button>
      <strong className="min-w-28 text-center capitalize tabular-nums">
        {month.toLocaleDateString(i18n.language, {
          month: "long",
          year: "numeric",
        })}
      </strong>
      <Button
        variant="outline"
        size="icon"
        aria-label={t("summary.next")}
        onClick={() => onChange(addMonths(month, 1))}
      >
        <ChevronRight />
      </Button>
    </div>
  )
}
