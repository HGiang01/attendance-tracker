import assert from "node:assert/strict"
import { createServer as createHttpServer } from "node:http"
import { after, test } from "node:test"
import { createServer } from "vite"

const storage = new Map([["access_token", "expired"]])
Object.defineProperty(globalThis, "sessionStorage", {
  configurable: true,
  value: {
    getItem: (key) => storage.get(key) ?? null,
    setItem: (key, value) => storage.set(key, value),
    removeItem: (key) => storage.delete(key),
  },
})

const vite = await createServer({
  server: { middlewareMode: true, hmr: false, watch: null },
  optimizeDeps: { noDiscovery: true },
})
const { api } = await vite.ssrLoadModule("/src/lib/axios.ts")
const { readNotifications } = await vite.ssrLoadModule(
  "/src/features/notification/api/notification-stream.ts"
)

const realTimeout = globalThis.setTimeout
let keepOpen = false
let resumedFrom
let polled
let holdBack = false
const server = createHttpServer(async (request, response) => {
  if (request.url === "/auth/refresh") {
    response.setHeader("Content-Type", "application/json")
    return response.end(JSON.stringify({ access_token: "fresh" }))
  }
  if (request.headers.authorization !== "Bearer fresh") {
    response.statusCode = 401
    return response.end()
  }
  polled = request.url.endsWith("?poll=true")
  if (holdBack) return
  resumedFrom = request.headers["last-event-id"]
  response.setHeader("Content-Type", "text/event-stream")
  const bytes = Buffer.from(
    'id:5\n:connected\n\nid:6\ndata:{"requester":"Trần An"}\n\n:heartbeat\n\nid:7\ndata:{"requester":"B"}\n\n'
  )
  // Split inside a line and inside the multi-byte "ầ".
  const split = bytes.indexOf(Buffer.from("ầ")) + 1
  response.write(bytes.subarray(0, split))
  await new Promise((resolve) => setTimeout(resolve, 50))
  response.write(bytes.subarray(split))
  if (!keepOpen) response.end()
})
await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve))
api.defaults.baseURL = `http://127.0.0.1:${server.address().port}`
after(async () => {
  server.closeAllConnections()
  server.close()
  await vite.close()
})

test("refreshes the token and reads events split across chunks", async () => {
  storage.set("access_token", "expired")
  let opened = 0
  const received = []
  await readNotifications(
    new AbortController(),
    false,
    () => opened++,
    () => {},
    (notification) => received.push(notification.requester)
  )
  assert.equal(opened, 1)
  assert.deepEqual(received, ["Trần An", "B"])
  assert.equal(resumedFrom, undefined)
})

test("resumes after the last event and skips repeated ones", async () => {
  storage.set("last_notification_id", "6")
  const received = []
  await readNotifications(
    new AbortController(),
    true,
    () => {},
    () => {},
    (notification) => received.push(notification.requester)
  )
  assert.equal(resumedFrom, "6")
  assert.equal(polled, true)
  assert.deepEqual(received, ["B"])
})

test("drops a connection that goes silent", async (t) => {
  storage.delete("last_notification_id")
  keepOpen = true
  const connection = new AbortController()
  let heldBack = 0
  const abort = t.mock.method(globalThis, "setTimeout", (callback, delay, ...args) =>
    realTimeout(callback, delay === 60_000 ? 300 : delay, ...args)
  )
  await assert.rejects(readNotifications(connection, false, () => {}, () => heldBack++, () => {}))
  assert.equal(connection.signal.aborted, true)
  assert.equal(heldBack, 0)
  abort.mock.restore()
})

test("stops reading an open stream when aborted", { timeout: 5000 }, async () => {
  storage.delete("last_notification_id")
  keepOpen = true
  const controller = new AbortController()
  await assert.rejects(
    readNotifications(
      controller,
      false,
      () => {},
      () => {},
      ({ requester }) => requester === "B" && controller.abort()
    )
  )
})

test("reports a proxy that holds the stream back", async (t) => {
  holdBack = true
  const connection = new AbortController()
  let heldBack = 0
  const timers = t.mock.method(globalThis, "setTimeout", (callback, delay, ...args) =>
    realTimeout(callback, delay === 8000 ? 300 : delay, ...args)
  )
  await assert.rejects(
    readNotifications(connection, false, () => {}, () => heldBack++, () => {})
  )
  assert.equal(heldBack, 1)
  timers.mock.restore()
})
