import assert from "node:assert/strict"
import test from "node:test"
import { shiftPhase } from "../src/features/attendance/shift-phase.ts"

const shift = {
  start: "08:30:00",
  breakStartTime: "12:00",
  breakEndTime: "13:00",
  end: "17:30:00",
}

const empty = [null, null]
test("shift opens 30 minutes early with exact second boundaries", () => {
  for (const [now, label, grade] of [
    ["07:59:59", "beforeShift", null],
    ["08:00", "shiftStart", "onTime"],
    ["08:30", "shiftStart", "onTime"],
    ["08:30:01", "shiftStart", "late"],
    ["09:00", "shiftStart", "late"],
    ["09:00:01", "shiftStart", "overdue"],
    ["16:59:59", "working", null],
    ["17:00", "shiftEnd", "onTime"],
    ["17:30:01", "shiftEnd", "late"],
    ["18:00:01", "shiftEnd", "overdue"],
  ]) {
    const phase = shiftPhase(shift, now, "OFFICE", empty)
    assert.equal(phase.label, label, now)
    assert.equal(phase.grade, grade, now)
  }
})
test("completed punches keep their timing even as the clock advances", () => {
  const phase = shiftPhase(shift, "20:00", "BUSINESS_TRIP", [
    "08:25:00",
    "17:42:00",
  ])
  assert.deepEqual(phase.grades, ["onTime", "late"])
  assert.equal(phase.grade, "late")
  assert.deepEqual(
    shiftPhase(shift, "20:00", "OFFICE", ["07:59:59", "18:00:01"]).grades,
    ["early", "overdue"]
  )
})
test("lunch milestones are informational unless field punches are required", () => {
  for (const mode of ["OFFICE", "BUSINESS_TRIP"]) {
    const phase = shiftPhase(shift, "12:10", mode, ["08:25", null])
    assert.equal(phase.label, "onBreak")
    assert.equal(phase.grade, null)
    assert.deepEqual(phase.grades, ["onTime", null])
  }
  const punches = ["08:25", null, null, null]
  for (const [now, label, grade] of [
    ["11:30", "lunchStart", "onTime"],
    ["12:10", "lunchStart", "late"],
    ["12:30", "lunchEnd", "onTime"],
    ["13:30", "lunchEnd", "late"],
    ["13:30:01", "lunchEnd", "overdue"],
    ["17:00", "shiftEnd", "onTime"],
  ]) {
    const phase = shiftPhase(shift, now, "FIELD", punches)
    assert.equal(phase.label, label, now)
    assert.equal(phase.grade, grade, now)
  }
})
test("field shifts without a break do not invent lunch deadlines", () => {
  const phase = shiftPhase({ start: "08:30", end: "17:30" }, "17:02", "FIELD", [
    "08:05",
    null,
    null,
    null,
  ])
  assert.deepEqual(phase.grades, ["onTime", null, null, "onTime"])
})
