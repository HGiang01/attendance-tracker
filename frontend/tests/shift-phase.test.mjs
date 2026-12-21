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
test("office check-in remains available until checkout opens", () => {
  for (const [now, label, grade] of [
    ["07:29:59", "beforeShift", null],
    ["07:30", "beforeShift", "early"],
    ["07:59:59", "beforeShift", "early"],
    ["08:00", "shiftStart", "onTime"],
    ["08:30", "shiftStart", "onTime"],
    ["08:30:01", "shiftStart", "late"],
    ["09:00", "shiftStart", "late"],
    ["09:00:01", "shiftStart", "late"],
    ["16:59:59", "working", null],
    ["17:00", "working", null],
    ["17:29:59", "working", null],
    ["17:30", "shiftEnd", "onTime"],
    ["17:30:01", "shiftEnd", "onTime"],
    ["18:00", "shiftEnd", "onTime"],
    ["18:00:01", "shiftEnd", "late"],
    ["23:59:59", "shiftEnd", "late"],
  ]) {
    const phase = shiftPhase(shift, now, "OFFICE", empty)
    assert.equal(phase.label, label, now)
    assert.equal(phase.grade, grade, now)
    if (now === "17:29:59") assert.deepEqual(phase.grades, ["late", null])
  }
})

test("a custom window changes grades without opening checkout early", () => {
  const grades = (now) => shiftPhase(shift, now, "OFFICE", empty, [], 10).grades
  assert.equal(grades("08:19:59")[0], "early")
  assert.equal(grades("08:20")[0], "onTime")
  assert.equal(grades("17:29:59")[1], null)
  assert.deepEqual(grades("17:30"), [null, "onTime"])
  assert.equal(grades("17:40")[1], "onTime")
  assert.equal(grades("17:40:01")[1], "late")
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
    ["early", "late"]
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

test("office preserves a late grade when the displayed time loses milliseconds", () => {
  const phase = shiftPhase(shift, "12:00", "OFFICE", ["08:30", null], ["LATE", "WAITING"])
  assert.equal(phase.grades[0], "late")
})

test("office uses saved results for a missed entry and early checkout", () => {
  const phase = shiftPhase(
    shift,
    "18:00",
    "OFFICE",
    [null, "17:15"],
    ["MISSED", "EARLY"]
  )
  assert.deepEqual(phase.grades, ["missed", "early"])
  assert.equal(phase.grade, "early")
})
