import { useCallback, useState } from "react"
import { format } from "date-fns"
import { useTranslation } from "react-i18next"
import { DatePicker } from "@/components/shared/date-picker"
import { Field, FieldLabel } from "@/components/ui/field"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { auditActions, useAuditLogs } from "../api/audit-logs"
import { LoadState } from "./load-state"
import { Pagination } from "./pagination"
import { SearchField } from "./search-field"

// These hold codes such as APPROVED. Other fields hold names typed by people.
const codeFields = [
  "status",
  "decision",
  "role",
  "workMode",
  "type",
  "limitUnit",
  "limitPeriod",
  "rules",
]

export function AuditLog() {
  const { t, i18n } = useTranslation("admin")
  const [keyword, setKeyword] = useState("")
  const [action, setAction] = useState("")
  const [from, setFrom] = useState<Date>()
  const [to, setTo] = useState<Date>()
  const [page, setPage] = useState(0)
  const logs = useAuditLogs({
    search: keyword,
    action,
    from: from && format(from, "yyyy-MM-dd"),
    to: to && format(to, "yyyy-MM-dd"),
    page,
  })
  const search = useCallback((text: string) => {
    setKeyword(text)
    setPage(0)
  }, [])

  // Values are stored as text, so a code or field added later is shown as it is.
  const translate = (group: "fields" | "values", key: string) =>
    i18n.exists(`admin:${group}.${key}`)
      ? t(`${group}.${key}` as "values.ACTIVE")
      : key
  const display = (field: string, value?: string) => {
    if (!value) return "—"
    if (!codeFields.includes(field)) return value
    // A rule such as "LEVEL → 1" ends with its approval level.
    return value
      .replace(/ → (\d)/g, (_, level) => ": " + t("audit.level", { level }))
      .replace(/[A-Z][A-Z0-9_]+/g, (code) => translate("values", code))
  }

  return (
    <>
      <div className="grid items-end gap-3 md:grid-cols-4">
        <SearchField
          className="h-11"
          label={t("audit.person")}
          onSearch={search}
        />
        <Field className="gap-1.5">
          <FieldLabel htmlFor="audit-action">{t("audit.action")}</FieldLabel>
          <NativeSelect
            id="audit-action"
            className="w-full [&_select]:h-11"
            value={action}
            onChange={(event) => {
              setAction(event.target.value)
              setPage(0)
            }}
          >
            <NativeSelectOption value="">
              {t("audit.allActions")}
            </NativeSelectOption>
            {auditActions.map((item) => (
              <NativeSelectOption key={item} value={item}>
                {t(`actions.${item}`)}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </Field>
        <DatePicker
          name="from"
          label={t("audit.from")}
          required={false}
          value={from}
          onChange={(date) => {
            setFrom(date)
            setPage(0)
          }}
        />
        <DatePicker
          name="to"
          label={t("audit.to")}
          required={false}
          value={to}
          min={from}
          onChange={(date) => {
            setTo(date)
            setPage(0)
          }}
        />
      </div>
      {!logs.data ? (
        <LoadState failed={logs.isError} onRetry={() => void logs.refetch()} />
      ) : !logs.data.items.length ? (
        <p role="status" className="py-8 text-center text-muted-foreground">
          {t("audit.empty")}
        </p>
      ) : (
        <>
          <ul className="grid gap-3">
            {logs.data.items.map((log) => {
              const fields = [
                ...new Set([
                  ...Object.keys(log.oldValues),
                  ...Object.keys(log.newValues),
                ]),
              ].sort()
              return (
                <li
                  key={log.id}
                  className="grid gap-2 border bg-card p-4 text-sm wrap-anywhere"
                >
                  <div className="flex flex-wrap justify-between gap-x-4 gap-y-1">
                    <strong>{t(`actions.${log.action}`)}</strong>
                    <time
                      dateTime={log.createdAt}
                      className="text-muted-foreground tabular-nums"
                    >
                      {format(new Date(log.createdAt), "HH:mm dd/MM/yyyy")}
                    </time>
                  </div>
                  <p>
                    {t("audit.actor")}: {log.actorName}
                    {log.action !== "SETTINGS_UPDATED" && (
                      <>
                        <br />
                        {t("audit.target")}: {log.targetName}
                      </>
                    )}
                  </p>
                  {fields.length > 0 && (
                    <dl className="grid gap-1 border-t pt-2">
                      {fields.map((field) => (
                        <div key={field}>
                          <dt className="inline text-muted-foreground">
                            {translate("fields", field)}:{" "}
                          </dt>
                          <dd className="inline">
                            {display(field, log.oldValues[field])} →{" "}
                            {display(field, log.newValues[field])}
                          </dd>
                        </div>
                      ))}
                    </dl>
                  )}
                </li>
              )
            })}
          </ul>
          <Pagination
            page={page}
            total={logs.data.total}
            pageSize={logs.data.pageSize}
            onChange={setPage}
          />
        </>
      )}
    </>
  )
}
