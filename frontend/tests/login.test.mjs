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
