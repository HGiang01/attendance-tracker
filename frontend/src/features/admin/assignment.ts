type Option = { id: string; name: string; level: number }

export type AssignmentOptions = {
  managers: Option[]
  positions: Option[]
  projects: {
    id: string
    name: string
    shifts: { id: string; name: string; startTime: string; endTime: string }[]
  }[]
}

/** A manager is exactly one level above, so level 2 has none. */
export function eligibleManagers(
  options: AssignmentOptions,
  positionId: string,
  userId: string
) {
  const level = options.positions.find(({ id }) => id === positionId)?.level
  if (level === undefined) return []
  return options.managers.filter(
    (manager) => manager.level === level + 1 && manager.id !== userId
  )
}

export function canWorkInField(options: AssignmentOptions, positionId: string) {
  return options.positions.find(({ id }) => id === positionId)?.level === 0
}

export function shiftsOf(options: AssignmentOptions, projectId: string) {
  return options.projects.find(({ id }) => id === projectId)?.shifts ?? []
}
