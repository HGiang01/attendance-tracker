import { useState } from "react"
import { format } from "date-fns"
import { vi, enUS } from "react-day-picker/locale"
import { CalendarDays } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { Calendar } from "@/components/ui/calendar"
import {
  Popover,
  PopoverContent,
  PopoverTrigger,
} from "@/components/ui/popover"

type DatePickerProps = {
  name: string
  label: string
  required: boolean
  value?: Date
  min?: Date
  onChange: (date?: Date) => void
}

export function DatePicker({
  name,
  label,
  required,
  value,
  min,
  onChange,
}: DatePickerProps) {
  const [open, setOpen] = useState(false)
  const { t, i18n } = useTranslation("common")
  const locale = i18n.resolvedLanguage === "vi" ? vi : enUS
  const display = value ? format(value, "dd/MM/yyyy") : t("pickDate")
  return (
    <div className="grid min-w-0 gap-1.5">
      <label htmlFor={"date-" + name} className="text-sm font-semibold">
        {label}
        {required && <span className="text-destructive"> *</span>}
      </label>
      <input
        type="hidden"
        name={name}
        value={value ? format(value, "yyyy-MM-dd") : ""}
      />
      <Popover open={open} onOpenChange={setOpen}>
        <PopoverTrigger
          render={
            <Button
              id={"date-" + name}
              type="button"
              variant="outline"
              className="h-11 w-full justify-between bg-muted px-2.5 text-sm font-normal dark:bg-muted"
            />
          }
          aria-label={label + " " + display}
        >
          <span className={value ? undefined : "text-muted-foreground"}>
            {display}
          </span>
          <CalendarDays className="size-4 text-muted-foreground" />
        </PopoverTrigger>
        <PopoverContent
          align="start"
          className="max-h-[var(--available-height)] w-auto overflow-auto p-0"
          aria-label={label}
        >
          <Calendar
            mode="single"
            locale={locale}
            selected={value}
            defaultMonth={value ?? min}
            disabled={min ? { before: min } : undefined}
            className="[--cell-size:min(2.5rem,12vw)]"
            autoFocus
            onSelect={(date) => {
              onChange(date)
              setOpen(false)
            }}
          />
        </PopoverContent>
      </Popover>
    </div>
  )
}
