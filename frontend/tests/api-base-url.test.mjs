import assert from "node:assert/strict"
import test from "node:test"
import { devApiBaseUrl } from "../src/lib/api-base-url.ts"

test("sends local API calls through the Vite proxy", () => {
  assert.equal(devApiBaseUrl("http://localhost:8080/api/v1"), "/api/v1")
})

test("keeps relative paths and separately hosted APIs", () => {
  for (const url of ["/api/v1", "https://api.example.com:8443/api/v1"]) {
    assert.equal(devApiBaseUrl(url), url)
  }
})
