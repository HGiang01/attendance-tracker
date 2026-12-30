import assert from "node:assert/strict"
import test from "node:test"
import {
  canWorkInField,
  eligibleManagers,
  shiftsOf,
} from "../src/features/admin/assignment.ts"
import {
  displayMonth,
  endedMonths,
  formatBytes,
} from "../src/features/admin/month-format.ts"

const options = {
  positions: [0, 1, 2].map((level) => ({ id: `p${level}`, name: "", level })),
  managers: [
    { id: "lead", name: "", level: 1 },
    { id: "director", name: "", level: 2 },
  ],
  projects: [{ id: "project", name: "", shifts: [{ id: "shift" }] }],
}

test("managers are exactly one level above and never the user", () => {
  const ids = (position, user) =>
    eligibleManagers(options, position, user).map(({ id }) => id)
  assert.deepEqual(ids("p0", "user"), ["lead"])
  assert.deepEqual(ids("p0", "lead"), [])
  assert.deepEqual(ids("p1", "user"), ["director"])
  assert.deepEqual(ids("p2", "user"), [])
  assert.deepEqual(ids("missing", "user"), [])
})

test("only level 0 works in the field and shifts follow the project", () => {
  assert.ok(canWorkInField(options, "p0"))
  assert.ok(!canWorkInField(options, "p1"))
  assert.equal(shiftsOf(options, "project").length, 1)
  assert.deepEqual(shiftsOf(options, "other"), [])
})

test("only ended months are offered, across years", () => {
  assert.deepEqual(endedMonths("2026-02-01", 3), [
    "2026-01",
    "2025-12",
    "2025-11",
  ])
  assert.equal(displayMonth("2026-11"), "11/2026")
})

test("sizes use the largest suitable unit", () => {
  assert.equal(formatBytes(0, "en"), "0 B")
  assert.equal(formatBytes(999, "en"), "999 B")
  assert.equal(formatBytes(719_900, "vi"), "719,9 KB")
  assert.equal(formatBytes(5e9, "vi"), "5 GB")
})
