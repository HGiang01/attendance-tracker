import assert from "node:assert/strict"
import test from "node:test"
import { portalRedirect } from "../src/app/portal-redirect.ts"

test("only guests can open login and signup routes", () => {
  for (const path of ["/login", "/signup", "/signup/", "/SIGNUP"]) {
    assert.equal(portalRedirect(path), null)
    assert.equal(portalRedirect(path, "MANAGER"), "/manager")
    assert.equal(portalRedirect(path, "EMPLOYEE"), "/")
    assert.equal(portalRedirect(path, "FIELD_WORKER"), "/")
  }
})

test("managers enter the portal without a redirect loop", () => {
  assert.equal(portalRedirect("/", "MANAGER"), "/manager")
  assert.equal(portalRedirect("/manager", "MANAGER"), null)
})

test("guests and other roles cannot open the manager portal", () => {
  assert.equal(portalRedirect("/"), null)
  assert.equal(portalRedirect("/manager"), "/login")
  for (const role of ["EMPLOYEE", "FIELD_WORKER"]) {
    assert.equal(portalRedirect("/", role), null)
    assert.equal(portalRedirect("/manager", role), "/")
  }
})
