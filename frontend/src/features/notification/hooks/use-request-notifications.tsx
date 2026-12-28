import { useQueryClient } from "@tanstack/react-query"
import { useEffect, useEffectEvent } from "react"
import { useNavigate } from "react-router"
import { toast } from "@/components/ui/sonner"
import {
  readNotifications,
  type RequestNotification,
} from "../api/notification-stream"
import { RequestNotificationCard } from "../components/request-notification-card"

const RECONNECT_DELAY = 5000
const POLL_DELAY = 10_000

export function useRequestNotifications(userId?: string) {
  const client = useQueryClient()
  const navigate = useNavigate()

  const showNotification = useEffectEvent(
    (notification: RequestNotification) => {
      const forApprover = notification.type === "APPROVAL_NEEDED"
      void client.invalidateQueries({
        queryKey: [forApprover ? "approvals" : "sent-requests", userId],
      })
      toast.custom(
        (id) => (
          <RequestNotificationCard
            notification={notification}
            onOpen={() => {
              toast.dismiss(id)
              navigate(
                forApprover
                  ? `/manager/requests/${notification.requestId}`
                  : "/requests"
              )
            }}
            onClose={() => toast.dismiss(id)}
          />
        ),
        { duration: 10_000 }
      )
    }
  )

  useEffect(() => {
    if (!userId) return
    let connection = new AbortController()
    let stopped = false
    let opened = false
    // Some proxies, such as dev tunnels, only deliver a response once it has ended.
    let polling = false
    let wake = () => {}

    function refreshAfterReconnect() {
      if (opened && !polling)
        for (const key of ["approvals", "sent-requests"])
          void client.invalidateQueries({ queryKey: [key, userId] })
      opened = true
    }

    async function listen() {
      while (!stopped) {
        connection = new AbortController()
        try {
          await readNotifications(
            connection,
            polling,
            refreshAfterReconnect,
            () => (polling = true),
            showNotification
          )
        } catch {
          // The server or network is unavailable. Try again below.
        }
        // An aborted connection was dead, so replace it at once.
        if (!connection.signal.aborted)
          await new Promise<void>((resolve) => {
            wake = resolve
            setTimeout(resolve, polling ? POLL_DELAY : RECONNECT_DELAY)
          })
      }
    }

    // Phones cut the connection in the background without telling the page.
    function reconnectWhenVisible() {
      if (document.visibilityState !== "visible") return
      connection.abort()
      wake()
    }

    void listen()
    document.addEventListener("visibilitychange", reconnectWhenVisible)
    return () => {
      stopped = true
      connection.abort()
      document.removeEventListener("visibilitychange", reconnectWhenVisible)
    }
  }, [userId, client])
}
