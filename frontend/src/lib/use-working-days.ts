import { useTranslation } from "react-i18next"
import { formatWorkingDays } from "./working-days"

export function useWorkingDays() {
  const { t } = useTranslation("common")
  const names = t("weekdays", { returnObjects: true }) as string[]
  const shortNames = t("shortWeekdays", { returnObjects: true }) as string[]
  return {
    names,
    shortNames,
    label: t("workingDays"),
    formatDays: (days?: number[]) => formatWorkingDays(days, names),
  }
}
