import { useTranslation } from "react-i18next"
import { useStorageUsage } from "../api/month-data"
import { displayMonth, formatBytes } from "../month-format"
import { LoadState } from "./load-state"

const cell = "px-2 py-3 text-right whitespace-nowrap tabular-nums sm:px-3"

export function StorageUsage() {
  const { t, i18n } = useTranslation("admin")
  const usage = useStorageUsage()

  if (!usage.data)
    return (
      <LoadState failed={usage.isError} onRetry={() => void usage.refetch()} />
    )

  const { months, unknown } = usage.data
  const describe = ({ files, bytes }: { files: number; bytes: number }) => (
    <>
      <span className="block font-medium">
        {formatBytes(bytes, i18n.language)}
      </span>
      <span className="text-xs text-muted-foreground">
        {t("storage.files", { count: files })}
      </span>
    </>
  )
  const sum = (items: { files: number; bytes: number }[]) =>
    items.reduce(
      (total, { files, bytes }) => ({
        files: total.files + files,
        bytes: total.bytes + bytes,
      }),
      { files: 0, bytes: 0 }
    )

  return (
    <>
      <p className="text-sm text-muted-foreground">{t("storage.hint")}</p>
      <div className="overflow-x-auto border bg-card">
        <table className="w-full text-sm">
          <thead className="border-b text-muted-foreground">
            <tr>
              <th
                scope="col"
                className="px-2 py-3 text-left font-medium sm:px-3"
              >
                {t("storage.month")}
              </th>
              {(["attendance", "requests", "total"] as const).map((key) => (
                <th
                  key={key}
                  scope="col"
                  className="px-2 py-3 text-right font-medium sm:px-3"
                >
                  {t(`storage.${key}`)}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y">
            {months.map(({ month, attendance, requests }) => (
              <tr key={month}>
                <th
                  scope="row"
                  className="px-2 py-3 text-left tabular-nums sm:px-3"
                >
                  {displayMonth(month)}
                </th>
                <td className={cell}>{describe(attendance)}</td>
                <td className={cell}>{describe(requests)}</td>
                <td className={cell}>
                  {describe(sum([attendance, requests]))}
                </td>
              </tr>
            ))}
            <tr>
              <th scope="row" className="px-2 py-3 text-left sm:px-3">
                {t("storage.unknown")}
              </th>
              <td className={cell}>—</td>
              <td className={cell}>—</td>
              <td className={cell}>{describe(unknown)}</td>
            </tr>
          </tbody>
          <tfoot className="border-t bg-muted">
            <tr>
              <th scope="row" className="px-2 py-3 text-left sm:px-3">
                {t("storage.total")}
              </th>
              <td className={cell}>
                {describe(sum(months.map((month) => month.attendance)))}
              </td>
              <td className={cell}>
                {describe(sum(months.map((month) => month.requests)))}
              </td>
              <td className={cell}>
                {describe(
                  sum([
                    unknown,
                    ...months.flatMap((month) => [
                      month.attendance,
                      month.requests,
                    ]),
                  ])
                )}
              </td>
            </tr>
          </tfoot>
        </table>
      </div>
    </>
  )
}
