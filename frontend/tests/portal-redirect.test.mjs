import assert from "node:assert/strict"
import test from "node:test"
import { portalRedirect } from "../src/app/portal-redirect.ts"

test("only guests can open login and signup routes", () => {
  for (const path of ["/login", "/signup", "/signup/", "/SIGNUP"]) {
    assert.equal(portalRedirect(path), null)
    assert.equal(portalRedirect(path, "MANAGER"), "/manager")
    assert.equal(portalRedirect(path, "MANAGER", true), "/")
    assert.equal(portalRedirect(path, "EMPLOYEE"), "/")
    assert.equal(portalRedirect(path, "FIELD_WORKER"), "/")
  }
})

test("request pages are available to all signed-in roles", () => {
  for (const path of ["/requests", "/requests/new"]) {
    assert.equal(portalRedirect(path), "/login")
    assert.equal(portalRedirect(path, "EMPLOYEE", true), null)
  }
})

test("account is available to all signed-in roles", () => {
  assert.equal(portalRedirect("/account"), "/login")
  for (const role of ["EMPLOYEE", "FIELD_WORKER", "MANAGER", "ADMIN"]) {
    assert.equal(portalRedirect("/account", role), null)
  }
})

test("admins enter their own portal and nobody else can", () => {
  for (const path of ["/", "/login", "/signup"]) {
    assert.equal(portalRedirect(path, "ADMIN", false), "/admin")
    assert.equal(portalRedirect(path, "ADMIN", true), "/admin")
  }
  for (const path of ["/admin", "/admin/users", "/ADMIN/audit"]) {
    assert.equal(portalRedirect(path), "/login")
    assert.equal(portalRedirect(path, "ADMIN"), null)
    for (const role of ["EMPLOYEE", "FIELD_WORKER", "MANAGER"])
      assert.equal(portalRedirect(path, role), "/")
  }
  assert.equal(portalRedirect("/manager", "ADMIN"), "/")
})

test("personal attendance follows the attendance flag independently of role", () => {
  assert.equal(portalRedirect("/attendance"), "/login")
  for (const role of ["EMPLOYEE", "FIELD_WORKER", "MANAGER"]) {
    assert.equal(portalRedirect("/", role, true), null)
    assert.equal(
      portalRedirect("/", role, false),
      role === "MANAGER" ? "/manager" : "/account"
    )
  }
  assert.equal(portalRedirect("/manager", "MANAGER", true), null)
})

test("managers enter the portal without a redirect loop", () => {
  assert.equal(portalRedirect("/", "MANAGER"), "/manager")
  assert.equal(portalRedirect("/manager", "MANAGER"), null)
})

test("guests and other roles cannot open the manager portal", () => {
  assert.equal(portalRedirect("/"), null)
  assert.equal(portalRedirect("/manager"), "/login")
  for (const role of ["EMPLOYEE", "FIELD_WORKER"]) {
    assert.equal(portalRedirect("/", role, true), null)
    assert.equal(portalRedirect("/manager", role), "/")
  }
})
