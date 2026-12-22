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
test("office grades switch at the configured punch boundaries", () => {
  for (const [now, label, grade] of [
    ["07:29:59", "beforeShift", null],
    ["07:30", "beforeShift", null],
    ["07:59:59", "beforeShift", null],
    ["08:00", "earlyCheckIn", "early"],
    ["08:30", "checkInWindow", "early"],
    ["08:30:01", "checkInWindow", "late"],
    ["09:00", "checkInWindow", "late"],
    ["09:00:01", "working", "missed"],
    ["16:59:59", "working", "missed"],
    ["17:00", "endingSoon", "missed"],
    ["17:29:59", "endingSoon", "missed"],
    ["17:30", "checkOutWindow", "dedicated"],
    ["17:30:01", "checkOutWindow", "dedicated"],
    ["18:00", "checkOutWindow", "dedicated"],
    ["18:00:01", "afterShift", "late"],
    ["23:59:59", "afterShift", "late"],
  ]) {
    const phase = shiftPhase(shift, now, "OFFICE", empty)
    assert.equal(phase.label, label, now)
    assert.equal(phase.grades[now < "17:30" ? 0 : 1], grade, now)
    if (now === "17:29:59") assert.deepEqual(phase.grades, ["missed", null])
  }
})

test("a custom window changes grades without opening checkout early", () => {
  const grades = (now) => shiftPhase(shift, now, "OFFICE", empty, [], 10).grades
  assert.equal(grades("08:19:59")[0], null)
  assert.equal(grades("08:20")[0], "early")
  assert.equal(grades("17:29:59")[1], null)
  assert.deepEqual(grades("17:30"), ["missed", "dedicated"])
  assert.equal(grades("17:40")[1], "dedicated")
  assert.equal(grades("17:40:01")[1], "late")
})
test("completed punches keep their timing even as the clock advances", () => {
  const phase = shiftPhase(shift, "20:00", "BUSINESS_TRIP", [
    "08:25:00",
    "17:42:00",
  ])
  assert.deepEqual(phase.grades, ["early", "dedicated"])
  assert.equal(phase.label, "afterShift")
  assert.deepEqual(
    shiftPhase(shift, "20:00", "OFFICE", ["07:59:59", "18:00:01"]).grades,
    ["early", "late"]
  )
})
test("lunch milestones are informational unless field punches are required", () => {
  for (const mode of ["OFFICE", "BUSINESS_TRIP"]) {
    const phase = shiftPhase(shift, "12:10", mode, ["08:25", null])
    assert.equal(phase.label, "onBreak")
    assert.deepEqual(phase.grades, ["early", null])
  }
  const punches = ["08:25", null, null, null]
  for (const [now, index, grade] of [
    ["11:30", 1, "early"],
    ["12:10", 1, "dedicated"],
    ["12:30", 2, "early"],
    ["13:30", 2, "late"],
    ["13:30:01", 2, "missed"],
    ["17:00", 3, "early"],
  ]) {
    const phase = shiftPhase(shift, now, "FIELD", punches)
    assert.equal(phase.grades[index], grade, now)
  }
})
test("field shifts without a break do not invent lunch deadlines", () => {
  const phase = shiftPhase({ start: "08:30", end: "17:30" }, "17:02", "FIELD", [
    "08:05",
    null,
    null,
    null,
  ])
  assert.deepEqual(phase.grades, ["early", null, null, "early"])
})

test("office preserves a late grade when the displayed time loses milliseconds", () => {
  const phase = shiftPhase(
    shift,
    "12:00",
    "OFFICE",
    ["08:30", null],
    ["LATE", "WAITING"]
  )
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
  assert.equal(phase.label, "checkOutWindow")
})

test("the live badge uses shift times even after a late punch", () => {
  for (const [now, label] of [
    ["08:19:59", "beforeShift"],
    ["08:20", "earlyCheckIn"],
    ["08:40", "checkInWindow"],
    ["08:40:01", "working"],
    ["12:00", "onBreak"],
    ["13:00", "working"],
    ["17:20", "endingSoon"],
    ["17:30", "checkOutWindow"],
    ["17:40:01", "afterShift"],
  ]) {
    const phase = shiftPhase(
      shift,
      now,
      "OFFICE",
      ["08:35", null],
      ["LATE", "WAITING"],
      10
    )
    assert.equal(phase.label, label, now)
    assert.equal(phase.grades[0], "late")
  }
})
