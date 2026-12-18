import assert from "node:assert/strict"
import test from "node:test"
import {
  locationBlocker,
  locationDeniedKey,
  locationRequests,
} from "../src/features/attendance/location-request.ts"

test("location settings follow the device, including iPad desktop mode and touch PCs", () => {
  for (const userAgent of ["Android", "iPhone", "Macintosh"]) {
    assert.equal(
      locationDeniedKey({ userAgent, maxTouchPoints: 5 }),
      "deniedMobile"
    )
  }
  assert.equal(
    locationDeniedKey({ userAgent: "Windows NT", maxTouchPoints: 10 }),
    "deniedDesktop"
  )
  assert.equal(
    locationDeniedKey({ userAgent: "Macintosh", maxTouchPoints: 0 }),
    "deniedDesktop"
  )
})

test("explains insecure LAN and unsupported browsers separately", () => {
  assert.equal(locationBlocker(false, false), "insecure")
  assert.equal(locationBlocker(true, false), "unsupported")
  assert.equal(locationBlocker(true, true), null)
})

test("a rejected manual request reports a block and resumes once permission changes", () => {
  const calls = []
  const failures = []
  const session = locationRequests(
    {
      getCurrentPosition(success, failure) {
        calls.push({ success, failure })
      },
    },
    () => {},
    (_, manual) => failures.push(manual)
  )
  session.poll()
  calls[0].failure({ code: 1 })
  session.retry()
  calls[1].failure({ code: 1 })
  assert.deepEqual(failures, [false, true])
  session.permissionChanged("denied")
  session.poll()
  assert.equal(calls.length, 2)
  session.permissionChanged("granted")
  assert.equal(calls.length, 3)
})

test("request on entry, stop on denial and retry synchronously on tap", () => {
  const calls = []
  const results = []
  const session = locationRequests(
    {
      getCurrentPosition(success, failure) {
        calls.push({ success, failure })
      },
    },
    (position) => results.push(position),
    (error) => results.push(error.code)
  )
  session.poll()
  session.poll()
  assert.equal(calls.length, 1)
  calls[0].failure({ code: 1 })
  session.poll()
  assert.equal(calls.length, 1)
  session.retry()
  assert.equal(calls.length, 2)
  calls[1].success("fix")
  session.poll()
  assert.equal(calls.length, 3)
  session.stop()
  calls[2].success("late")
  assert.deepEqual(results, [1, "fix"])
})

test("manual request takes priority when automatic prompt is pending", () => {
  const calls = []
  const results = []
  const session = locationRequests(
    {
      getCurrentPosition(success, failure) {
        calls.push({ success, failure })
      },
    },
    (position) => results.push(position),
    (error) => results.push(error.code)
  )
  session.poll()
  session.retry()
  calls[1].success("fix")
  calls[0].failure({ code: 1 })
  assert.deepEqual(results, ["fix"])
})
