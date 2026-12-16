import assert from "node:assert/strict"
import test from "node:test"
import { devApiBaseUrl } from "../src/lib/api-base-url.ts"

test("uses the Vite host and keeps the backend port and path", () => {
  const url = "http://localhost:8080/api/v1"
  assert.equal(devApiBaseUrl(url, "localhost"), url)
  assert.equal(devApiBaseUrl(url, "192.168.1.10"), "http://192.168.1.10:8080/api/v1")
})

test("keeps relative paths and separately hosted APIs", () => {
  for (const url of ["/api/v1", "https://api.example.com:8443/api/v1"]) {
    assert.equal(devApiBaseUrl(url, "192.168.1.10"), url)
  }
})
