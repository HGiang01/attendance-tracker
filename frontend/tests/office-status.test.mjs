import assert from "node:assert/strict"
import test from "node:test"
import { officeStatus as status } from "../src/features/attendance/office-status.ts"

// Without an approved absence the expected time is the scheduled time.
const officeStatus = (slots, ...rest) =>
  status(
    slots.map((slot) => ({ expectedTime: slot.scheduledTime, ...slot })),
    ...rest
  )
const time = (clock) => "2026-12-18T" + clock + "+07:00"
const entry = {
  workMode: "OFFICE",
  scheduledTime: time("08:00"),
  eventType: "CHECK_IN",
  event: null,
  status: "WAITING",
}
const exit = { ...entry, eventType: "CHECK_OUT", scheduledTime: time("17:00") }

test("office check-in opens one window before shift start", () => {
  const plan = [{ ...entry, scheduledTime: time("07:00") }, exit]
  const allowed = (at, minutes) =>
    officeStatus(plan, new Date(time(at)), minutes).canRecord
  assert.equal(allowed("06:29:59", 30), false)
  assert.equal(allowed("06:30", 30), true)
  assert.equal(allowed("06:49:59", 10), false)
  assert.equal(allowed("06:50", 10), true)
  assert.equal(allowed("07:10", 10), true)
  assert.equal(allowed("07:10:01", 10), false)
})

test("office changes to checkout at shift end even without an entry", () => {
  const plan = [entry, exit]
  assert.equal(
    officeStatus(plan, new Date(time("16:59:59"))).activeScheduleIndex,
    0
  )
  assert.deepEqual(officeStatus(plan, new Date(time("17:00"))), {
    activeScheduleIndex: 1,
    canRecord: true,
    punchTimes: [null, null],
    finished: false,
  })
})

test("a missed entry stays empty when only checkout was recorded", () => {
  const plan = [
    { ...entry, status: "MISSED" },
    { ...exit, status: "LATE", event: { time: time("21:28") } },
  ]
  assert.deepEqual(officeStatus(plan, new Date(time("21:29"))).punchTimes, [
    null,
    "21:28:00",
  ])
})

test("a saved entry cannot be punched twice before checkout", () => {
  const plan = [
    { ...entry, status: "EARLY", event: { time: "2026-12-18T01:00:00Z" } },
    exit,
  ]
  const morning = officeStatus(plan, new Date(time("10:00")))
  assert.equal(morning.canRecord, false)
  assert.deepEqual(morning.punchTimes, ["08:00:00", null])
  assert.equal(officeStatus(plan, new Date(time("16:59:59"))).canRecord, false)
  assert.equal(officeStatus(plan, new Date(time("17:00"))).canRecord, true)
})

test("field selects the current photo slot even after missed punches", () => {
  const plan = [
    entry,
    { ...exit, scheduledTime: time("12:00") },
    { ...entry, scheduledTime: time("13:00") },
    exit,
  ].map((slot) => ({ ...slot, workMode: "FIELD" }))
  const at = (clock) => officeStatus(plan, new Date(time(clock)), 15)
  assert.equal(at("08:15:01").canRecord, false)
  assert.equal(at("11:45").activeScheduleIndex, 1)
  assert.equal(at("12:45").activeScheduleIndex, 2)
  assert.equal(at("13:15:01").canRecord, false)
  assert.equal(at("16:45").activeScheduleIndex, 3)
})

test("trip checkout opens one window before shift end and cannot repeat", () => {
  const plan = [entry, exit].map((slot) => ({
    ...slot,
    workMode: "BUSINESS_TRIP",
  }))
  const at = (clock) => officeStatus(plan, new Date(time(clock)), 10)
  assert.equal(at("16:49").canRecord, false)
  assert.equal(at("16:50").canRecord, true)
  plan[1].event = { time: time("16:50") }
  assert.equal(at("16:51").canRecord, false)
})

test("approved absences move punch windows without moving the schedule", () => {
  const late = [{ ...entry, expectedTime: time("09:00") }, exit]
  const at = (plan, clock) => officeStatus(plan, new Date(time(clock)))
  assert.equal(at(late, "09:30").canRecord, true)
  assert.equal(at(late, "09:30:01").canRecord, false)
  const early = [entry, { ...exit, expectedTime: time("15:00") }]
  assert.equal(at(early, "14:59").canRecord, false)
  assert.equal(at(early, "15:00").canRecord, true)
  const afternoonOff = [
    entry,
    { ...exit, scheduledTime: time("12:00"), event: { time: time("12:00") } },
    { ...entry, scheduledTime: time("13:00"), expectedTime: null },
    { ...exit, expectedTime: null },
  ].map((slot) => ({ ...slot, workMode: "FIELD" }))
  assert.equal(at(afternoonOff, "17:00").activeScheduleIndex, 1)
  assert.equal(at(afternoonOff, "17:00").finished, true)
})

test("overtime opens after the regular checkout", () => {
  const overtime = { workMode: "OVERTIME" }
  const plan = [
    { ...entry, status: "EARLY", event: { time: time("08:00") } },
    { ...exit },
    { ...entry, ...overtime, scheduledTime: time("17:30") },
    { ...exit, ...overtime, scheduledTime: time("19:30") },
  ]
  const at = (clock) => officeStatus(plan, new Date(time(clock)))
  assert.equal(at("10:00").activeScheduleIndex, 0)
  assert.equal(at("17:10").activeScheduleIndex, 1)
  Object.assign(plan[1], { status: "LATE", event: { time: time("17:10") } })
  assert.equal(at("17:11").activeScheduleIndex, 2)
  assert.equal(at("17:11").canRecord, true)
  assert.equal(at("19:00").activeScheduleIndex, 3)
  assert.equal(at("19:00").finished, false)
})

test("field keeps four scheduled punches and business trips keep two", () => {
  for (const [workMode, count] of [
    ["FIELD", 4],
    ["BUSINESS_TRIP", 2],
  ]) {
    const plan = Array.from({ length: count }, () => ({ ...entry, workMode }))
    assert.equal(officeStatus(plan, new Date()).punchTimes.length, count)
  }
})
