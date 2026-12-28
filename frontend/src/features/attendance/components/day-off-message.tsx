import { CalendarOff } from "lucide-react"
import { useTranslation } from "react-i18next"

export function DayOffMessage({ date, leave }: { date: Date; leave: boolean }) {
  const { t, i18n } = useTranslation("attendance")
  const reason = leave ? "leave" : "shift"

  return (
    <section className="m-auto grid max-w-110 justify-items-center gap-3 text-center">
      <span className="grid size-11 place-items-center bg-primary text-primary-foreground">
        <CalendarOff aria-hidden className="size-5" />
      </span>
      <div>
        <h1 className="text-lg font-semibold">{t(`dayOff.${reason}.title`)}</h1>
        <p className="text-sm text-muted-foreground first-letter:uppercase">
          {date.toLocaleDateString(i18n.resolvedLanguage, {
            weekday: "long",
            day: "2-digit",
            month: "2-digit",
            year: "numeric",
            timeZone: "Asia/Ho_Chi_Minh",
          })}
        </p>
      </div>
      <p role="status" className="text-sm text-balance">
        {t(`dayOff.${reason}.text`)}
      </p>
    </section>
  )
}
