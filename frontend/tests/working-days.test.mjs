import assert from "node:assert/strict"
import test from "node:test"
import { formatWorkingDays } from "../src/lib/working-days.ts"

const names = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]

test("summarizes consecutive days without including gaps", () => {
  assert.equal(formatWorkingDays([1, 2, 3, 4, 5, 6], names), "Mon – Sat")
  assert.equal(formatWorkingDays([7, 1, 2, 4], names), "Mon – Tue, Thu, Sun")
  assert.equal(formatWorkingDays([7], names), "Sun")
  assert.equal(formatWorkingDays(undefined, names), "")
})
