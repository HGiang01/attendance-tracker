export const weekdays = [1, 2, 3, 4, 5, 6, 7]

export function formatWorkingDays(
  days: number[] | undefined,
  names: readonly string[]
) {
  const selected = weekdays.filter((day) => days?.includes(day))
  const ranges: string[] = []
  for (let i = 0; i < selected.length; i++) {
    const start = selected[i]
    while (selected[i + 1] === selected[i] + 1) i++
    const end = selected[i]
    ranges.push(
      start === end
        ? names[start - 1]
        : names[start - 1] + " – " + names[end - 1]
    )
  }
  return ranges.join(", ")
}
