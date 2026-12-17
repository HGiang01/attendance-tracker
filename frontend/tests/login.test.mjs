import assert from "node:assert/strict"
import { after, test } from "node:test"
import { createServer } from "vite"

const storage = new Map()
Object.defineProperty(globalThis, "sessionStorage", {
  configurable: true,
  value: {
    getItem: (key) => storage.get(key) ?? null,
    setItem: (key, value) => storage.set(key, value),
  },
})

const vite = await createServer({
  server: { middlewareMode: true, hmr: false, watch: null },
  optimizeDeps: { noDiscovery: true },
})
after(() => vite.close())
const { api } = await vite.ssrLoadModule("/src/lib/axios.ts")
const { login, loginErrorKey } = await vite.ssrLoadModule(
  "/src/features/auth/api/login.ts"
)
const { currentUserOptions } = await vite.ssrLoadModule(
  "/src/features/auth/api/get-me.ts"
)

test("skip profile lookup without a usable session token", () => {
  assert.equal(currentUserOptions().enabled, false)
  storage.set("access_token", " ")
  assert.equal(currentUserOptions().enabled, false)
  storage.clear()
})

test("omit access tokens on login and signup without clearing the session", async (t) => {
  storage.set("access_token", "restored")
  t.after(() => storage.clear())
  api.defaults.adapter = async (config) => ({ status: 200, config })
  for (const url of ["/auth/login", "/auth/signup", "/auth/signup-options", "/auth/login/?next=/", "/api/v1/auth/signup"]) {
    for (const headers of [{}, { authorization: "Bearer stale" }]) {
      const response = await api.post(url, {}, { headers })
      assert.equal(response.config.headers.has("Authorization"), false)
      assert.equal(response.config.withCredentials, true)
    }
  }
  const other = await api.get("/auth/login/history")
  assert.equal(other.config.headers.Authorization, "Bearer restored")
})

test("fetch the current profile with the session token", async (t) => {
  storage.set("access_token", "restored")
  t.after(() => storage.clear())
  const user = { id: "demo" }
  api.defaults.adapter = async (config) => {
    assert.equal(config.method, "get")
    assert.equal(config.url, "/users/me")
    assert.equal(config.headers.Authorization, "Bearer restored")
    return { data: user, status: 200, config }
  }
  const options = currentUserOptions()
  assert.equal(options.enabled, true)
  const { signal } = new AbortController()
  assert.deepEqual(await options.queryFn({ signal }), user)
})

for (const account of ["staff@example.com", "001234567890"]) {
  test(`sign in with ${account}`, async () => {
    const form = new FormData()
    form.set("account", ` ${account} `)
    form.set("password", " secret ")
    api.defaults.adapter = async (config) => {
      assert.equal(config.method, "post")
      assert.equal(config.url, "/auth/login")
      assert.equal(config.withCredentials, true)
      assert.deepEqual(JSON.parse(config.data), {
        account,
        password: " secret ",
      })
      return { data: { access_token: "test-token" }, status: 200, config }
    }
    await login(form)
    assert.equal(storage.get("access_token"), "test-token")
    storage.clear()
  })
}

test("reject missing access token", async () => {
  api.defaults.adapter = async (config) => ({ data: {}, status: 200, config })
  await assert.rejects(login(new FormData()), /Missing access token/)
  assert.equal(storage.has("access_token"), false)
})

test("use the current session token and stop sending it after removal", async () => {
  api.defaults.adapter = async (config) => ({ status: 200, config })
  storage.set("access_token", "restored")
  const authenticated = await api.get("/me")
  assert.equal(authenticated.config.headers.Authorization, "Bearer restored")
  storage.clear()
  const anonymous = await api.get("/me")
  assert.equal(anonymous.config.headers.Authorization, undefined)
})

test("distinguish inactive accounts from invalid credentials", () => {
  assert.equal(
    loginErrorKey({ isAxiosError: true, response: { status: 401 } }),
    "login.invalid"
  )
  assert.equal(
    loginErrorKey({
      isAxiosError: true,
      response: { status: 403, data: { errorCode: "USER_INACTIVE" } },
    }),
    "login.inactive"
  )
})
