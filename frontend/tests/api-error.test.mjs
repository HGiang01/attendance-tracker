import assert from "node:assert/strict"
import test from "node:test"
import { apiErrorToast } from "../src/lib/api-error.ts"

const problem = {
  detail: "Invalid signup details",
  status: 400,
  title: "Bad Request",
  errorCode: "INVALID_SIGNUP",
  timestamp: "2026-12-14T09:28:03.011244700Z",
}

function response(data) {
  return { isAxiosError: true, response: { data } }
}

test("shows the problem title and detail", () => {
  assert.deepEqual(apiErrorToast(response(problem), "Check details"), {
    message: problem.title,
    description: problem.detail,
  })
})

test("uses localized fallback for missing or malformed responses", () => {
  for (const error of [new Error(), response(null), response({ title: 1, detail: {} })]) {
    assert.deepEqual(apiErrorToast(error, "Try again"), {
      message: "Try again",
      description: undefined,
    })
  }
})
