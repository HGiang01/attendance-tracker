import assert from "node:assert/strict"
import test from "node:test"
import {
  officeConfig,
  meters,
  fresh,
  accuracyAllowed,
  locationAllowed,
} from "../src/features/attendance/location.ts"

test("GPS accuracy must be positive and strictly below the configured limit", () => {
  assert.ok(accuracyAllowed(49.99, 50))
  for (const value of [0, -1, 50, 109, NaN, Infinity, undefined]) {
    assert.ok(!accuracyAllowed(value, 50))
  }
  for (const limit of [0, -1, NaN, Infinity, 5]) {
    assert.ok(!accuracyAllowed(5, limit))
  }
})

test("only office work requires an office location and radius", () => {
  const office = officeConfig("0", "0", "50")
  const remote = { latitude: 10, longitude: 106 }
  assert.ok(locationAllowed("OFFICE", office, office))
  assert.ok(!locationAllowed("OFFICE", remote, office))
  assert.ok(!locationAllowed("OFFICE", remote, null))
  for (const mode of ["FIELD", "BUSINESS_TRIP"]) {
    assert.ok(locationAllowed(mode, remote, null))
    assert.ok(locationAllowed(mode, remote, office))
    assert.ok(!locationAllowed(mode, { latitude: 91, longitude: 20 }, null))
    assert.ok(!locationAllowed(mode, { latitude: 12, longitude: NaN }, office))
  }
})

test("invalid office settings never enable attendance", () => {
  for (const values of [
    ["", "0", "20"],
    ["10", "181", "1"],
    ["91", "0", "1"],
    ["0", "0", "0"],
    ["NaN", "1", "2"],
  ]) {
    assert.equal(officeConfig(...values), null)
  }
})

test("office distances use metres and support zero coordinates", () => {
  const office = officeConfig("0", "0", "50")
  assert.equal(meters(office, office), 0)
  assert.ok(meters(office, { latitude: 0, longitude: 0.0004 }) < office.radius)
  assert.ok(meters(office, { latitude: 0.0005, longitude: 0 }) > office.radius)
})

test("stale and future GPS readings are rejected", () => {
  assert.ok(fresh(1000, 6000))
  assert.ok(!fresh(1000, 6001))
  assert.ok(!fresh(6001, 6000))
})
