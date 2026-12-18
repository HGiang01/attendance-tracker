import assert from "node:assert/strict"
import test from "node:test"
import { officeStatus } from "../src/features/attendance/office-status.ts"

const start = { seq: 1, time: "2026-12-18T01:25:00Z" }
const end = { seq: 2, time: "2026-12-18T17:30:00+07:00" }

test("business trips have two slots and field work has four", () => {
  assert.equal(officeStatus([start, end], "BUSINESS_TRIP").seq, null)
  const field = officeStatus([start, end], "FIELD")
  assert.deepEqual(field.slots, ["08:25:00", "17:30:00", null, null])
  assert.equal(field.seq, 3)
  const third = { seq: 3, time: "2026-12-18T18:00:00+07:00" }
  const fourth = { seq: 4, time: "2026-12-18T19:00:00+07:00" }
  assert.equal(officeStatus([third, end, start], "FIELD").seq, 4)
  assert.deepEqual(officeStatus([fourth, third, end, start], "FIELD"), {
    seq: null,
    slots: ["08:25:00", "17:30:00", "18:00:00", "19:00:00"],
  })
})

test("empty day offers the first punch", () => {
  assert.deepEqual(officeStatus([]), {
    slots: [null, null],
    seq: 1,
  })
})
test("the first slot shows the Vietnam check-in time", () => {
  assert.deepEqual(officeStatus([start]), {
    slots: ["08:25:00", null],
    seq: 2,
  })
})
test("completed office day shows check-out even when events arrive newest first", () => {
  assert.deepEqual(officeStatus([end, start]), {
    slots: ["08:25:00", "17:30:00"],
    seq: null,
  })
})
