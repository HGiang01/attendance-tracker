import assert from "node:assert/strict"
import test from "node:test"
import {
  attendanceColors,
  punchGrade,
  timingGrade,
} from "../src/features/attendance/attendance-colors.ts"

test("live and saved punches use the monthly labels and colors", () => {
  for (const [eventType, timing, category, color] of [
    ["CHECK_IN", "late", "lateArrivalHours", "orange-500"],
    ["CHECK_IN", "early", "earlyArrivalHours", "cyan-500"],
    ["CHECK_OUT", "dedicated", "dedicatedHours", "pink-400"],
    ["CHECK_OUT", "early", "earlyDepartureHours", "yellow-400"],
    ["CHECK_OUT", "late", "lateDepartureHours", "violet-500"],
  ]) {
    const saved = punchGrade({ eventType, status: timing.toUpperCase() })
    assert.deepEqual(timingGrade(eventType, timing), saved)
    assert.equal(saved.label, "summary." + category)
    assert.equal(saved.color, attendanceColors[category])
    assert.equal(saved.color, "var(--color-" + color + ")")
  }
  assert.equal(attendanceColors.breakHours, "var(--color-gray-400)")
  assert.equal(attendanceColors.overtimeHours, "var(--color-emerald-500)")
})

test("only missed punches use red", () => {
  for (const type of ["CHECK_IN", "CHECK_OUT"]) {
    assert.equal(timingGrade(type, "missed").color, "var(--destructive)")
    assert.equal(timingGrade(type, null), null)
  }
})
