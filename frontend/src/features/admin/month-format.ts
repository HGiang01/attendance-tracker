/** Lists months before the current one, newest first. today is yyyy-MM-dd. */
export function endedMonths(today: string, count: number) {
  const [year, month] = today.split("-").map(Number)
  return Array.from({ length: count }, (_, index) => {
    const date = new Date(Date.UTC(year, month - 2 - index, 1))
    return date.toISOString().slice(0, 7)
  })
}

/** 2026-11 becomes 11/2026, which is also what an admin types to confirm. */
export function displayMonth(month: string) {
  return month.split("-").reverse().join("/")
}

/** Uses 1 KB = 1000 B like Backblaze, so both show the same number. */
export function formatBytes(bytes: number, language: string) {
  const units = ["B", "KB", "MB", "GB", "TB"]
  let unit = 0
  while (bytes >= 1000 && unit < units.length - 1) {
    bytes /= 1000
    unit++
  }
  const amount = bytes.toLocaleString(language, {
    maximumFractionDigits: unit ? 1 : 0,
  })
  return `${amount} ${units[unit]}`
}
