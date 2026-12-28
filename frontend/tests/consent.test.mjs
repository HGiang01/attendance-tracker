import assert from "node:assert/strict"
import { after, test } from "node:test"
import { createElement as h } from "react"
import { renderToString } from "react-dom/server"
import { createServer } from "vite"

const vite = await createServer({
  server: { middlewareMode: true, hmr: false, watch: null },
  optimizeDeps: { noDiscovery: true },
})
after(() => vite.close())
const { QueryClient, QueryClientProvider } = await vite.ssrLoadModule("@tanstack/react-query")
const { ConsentGate } = await vite.ssrLoadModule(
  "/src/features/consent/components/consent-gate.tsx"
)

function render(consents) {
  const client = new QueryClient()
  if (consents) client.setQueryData(["consents", "user"], consents)
  let mounted = false
  function Attendance() {
    mounted = true
    return "attendance"
  }
  const html = renderToString(
    h(
      QueryClientProvider,
      { client },
      h(
        ConsentGate,
        { userId: "user", purpose: "LOCATION_PHOTO", prompt: "prompt" },
        h(Attendance)
      )
    )
  )
  client.clear()
  return { mounted, prompted: html.includes("prompt") }
}

const active = { purpose: "LOCATION_PHOTO", active: true }

test("attendance never mounts without an active location and photo consent", () => {
  assert.deepEqual(render(), { mounted: false, prompted: false })
  for (const consents of [
    [],
    [{ ...active, active: false }],
    [{ ...active, purpose: "ACCOUNT" }],
  ])
    assert.deepEqual(render(consents), { mounted: false, prompted: true })
})

test("attendance mounts without asking again once the consent is active", () => {
  assert.deepEqual(render([active]), { mounted: true, prompted: false })
  assert.deepEqual(render([active, { ...active, active: false }]), {
    mounted: true,
    prompted: false,
  })
})
