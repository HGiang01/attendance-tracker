import { api } from "@/lib/axios"
import type { Form } from "@/lib/form-categories"

export type RequestNotification = {
  type: "APPROVAL_NEEDED" | "REQUEST_APPROVED" | "REQUEST_REJECTED"
  requestId: string
  formType: Form["type"]
  requester: string
}

// The server sends a heartbeat every 25 seconds.
const SILENCE_LIMIT = 60_000
// The server answers at once, so a longer wait means a proxy is holding the stream back.
const FIRST_DATA_LIMIT = 8000
// Survives a reload, such as when a phone discards a background tab.
const lastEventKey = "last_notification_id"

/** Reads the stream until it closes. EventSource cannot send the access token header. */
export async function readNotifications(
  connection: AbortController,
  poll: boolean,
  onOpen: () => void,
  onHeldBack: () => void,
  onNotification: (notification: RequestNotification) => void
) {
  // A phone that slept or changed networks leaves a dead connection that never reports an error.
  let silence = setTimeout(() => {
    onHeldBack()
    connection.abort()
  }, FIRST_DATA_LIMIT)
  function expectData() {
    clearTimeout(silence)
    silence = setTimeout(() => connection.abort(), SILENCE_LIMIT)
  }

  try {
    const { data } = await api.get<ReadableStream<BufferSource>>(
      "/notifications/stream",
      {
        adapter: "fetch",
        responseType: "stream",
        headers: {
          Accept: "text/event-stream",
          "Last-Event-ID": sessionStorage.getItem(lastEventKey) ?? undefined,
        },
        params: poll ? { poll } : undefined,
        signal: connection.signal,
      }
    )
    const reader = data.pipeThrough(new TextDecoderStream()).getReader()
    let buffer = ""
    let eventId = 0
    let opened = false
    while (true) {
      const { done, value } = await reader.read()
      if (done) return
      expectData()
      if (!opened) onOpen()
      opened = true

      // A chunk can end in the middle of a line. The rest arrives with the next one.
      const lines = (buffer + value).split("\n")
      buffer = lines.pop() ?? ""
      for (const line of lines) {
        if (line.startsWith("id:")) eventId = Number(line.slice(3))
        if (!line.startsWith("data:") && line !== "") continue

        const lastEventId = Number(sessionStorage.getItem(lastEventKey))
        // An event can be both replayed and sent live while the stream opens.
        if (line && eventId > lastEventId)
          onNotification(JSON.parse(line.slice(5)))
        if (eventId > lastEventId)
          sessionStorage.setItem(lastEventKey, String(eventId))
      }
    }
  } finally {
    clearTimeout(silence)
  }
}
