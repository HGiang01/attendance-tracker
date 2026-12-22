import assert from "node:assert/strict"
import test from "node:test"
import {
  formatAttendanceHours,
  getWorkDayAxisTicks,
} from "../src/features/attendance/attendance-hours.ts"

test("monthly totals show whole minutes without wrapping at 24 hours", () => {
  assert.equal(formatAttendanceHours(168.5), "168h30")
  assert.equal(formatAttendanceHours(0.016667), "0h01")
  assert.equal(formatAttendanceHours(0.999722), "0h59")
  assert.equal(formatAttendanceHours(0), "0h")
})


test("small workday totals use a compact axis", () => {
  assert.deepEqual(getWorkDayAxisTicks(0), [0, 1])
  assert.deepEqual(getWorkDayAxisTicks(1), [0, 1])
  assert.deepEqual(getWorkDayAxisTicks(2), [0, 1, 2])
})
test("monthly workday chart keeps a nonzero evenly spaced scale covering the largest total", () => {
  for (const maximum of [0, 1, 6, 22, 30, 31]) {
    const ticks = getWorkDayAxisTicks(maximum)
    assert.equal(ticks[0], 0)
    assert.ok(ticks.every(Number.isInteger))
    assert.ok(ticks[1] > 0)
    assert.ok(ticks.at(-1) >= maximum)
    ticks.forEach((tick, i) => assert.equal(tick, i * ticks[1]))
  }
})
