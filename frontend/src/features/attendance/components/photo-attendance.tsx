import { useEffect, useRef, useState, type ReactNode } from "react"
import {
  Camera,
  CameraOff,
  Check,
  LoaderCircle,
  SwitchCamera,
} from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { cn } from "@/lib/utils"

type Props = {
  header: ReactNode
  details: ReactNode
  permission: ReactNode
  enabled: boolean
  pending: boolean
  finished: boolean
  index: number
  submit: (photo: Blob) => void
}

function stopCamera(stream?: MediaStream) {
  stream?.getTracks().forEach((track) => track.stop())
}

// Encode the native camera frame without the preview's crop or text overlays.
function snapshot(video: HTMLVideoElement) {
  const canvas = document.createElement("canvas")
  canvas.width = video.videoWidth
  canvas.height = video.videoHeight
  const context = canvas.getContext("2d")
  if (!context || !canvas.width || !canvas.height)
    throw new Error("Camera unavailable")
  context.drawImage(video, 0, 0)
  return new Promise<Blob | null>((resolve) =>
    canvas.toBlob(resolve, "image/jpeg", 0.95)
  )
}

export function PhotoAttendance({
  header,
  details,
  permission,
  enabled,
  pending,
  finished,
  index,
  submit,
}: Props) {
  const { t } = useTranslation("attendance")
  const video = useRef<HTMLVideoElement>(null)
  const [front, setFront] = useState(true)
  const [attempt, setAttempt] = useState(0)
  const [ready, setReady] = useState(false)
  const [error, setError] = useState(false)
  const [capturing, setCapturing] = useState(false)
  const [visible, setVisible] = useState(!document.hidden)
  const busy = pending || capturing

  useEffect(() => {
    const update = () => setVisible(!document.hidden)
    document.addEventListener("visibilitychange", update)
    return () => document.removeEventListener("visibilitychange", update)
  }, [])

  useEffect(() => {
    const player = video.current
    if (!player || finished || !visible) return
    let disposed = false
    let stream: MediaStream | undefined

    function failed() {
      if (disposed) return
      stopCamera(stream)
      setReady(false)
      setError(true)
    }

    async function start(player: HTMLVideoElement) {
      try {
        const media = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: front ? "user" : { exact: "environment" } },
          audio: false,
        })
        if (disposed) return stopCamera(media)
        stream = media
        media.getVideoTracks()[0].onended = failed
        player.srcObject = media
        await player.play()
        if (!disposed) setReady(true)
      } catch {
        failed()
      }
    }

    void start(player)
    return () => {
      disposed = true
      stopCamera(stream)
      player.srcObject = null
    }
  }, [front, attempt, finished, visible])

  function restart(switchSide: boolean) {
    setReady(false)
    setError(false)
    if (switchSide) setFront(!front)
    else setAttempt(attempt + 1)
  }

  async function capture() {
    const player = video.current
    if (!player || !player.srcObject || !enabled || busy || !ready) return
    const source = player.srcObject
    setCapturing(true)
    try {
      const photo = await snapshot(player)
      if (!photo || player.srcObject !== source)
        throw new Error("Camera changed")
      submit(photo)
    } catch {
      toast.error(t("cameraError"))
    } finally {
      setCapturing(false)
    }
  }

  return (
    <>
      <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-y-auto text-sm lg:gap-5">
        {header}
        <section className="flex min-h-80 flex-1 flex-col border bg-card text-card-foreground">
          <div className="flex items-center justify-between gap-2 px-3 py-2 text-xs font-medium sm:px-5 sm:text-sm">
            <span className="flex items-center gap-2">
              <Camera className="size-4 text-sidebar-primary" />
              {finished
                ? t("photoDone")
                : t(front ? "frontCamera" : "rearCamera")}
              {ready && !finished && (
                <span className="size-2 rounded-full bg-primary" />
              )}
            </span>
            {!finished && (
              <Button
                variant="outline"
                size="sm"
                disabled={busy}
                onClick={() => restart(true)}
              >
                <SwitchCamera />
                {t("switchCamera")}
              </Button>
            )}
          </div>
          <div className="relative flex flex-1 flex-col justify-end overflow-hidden bg-muted">
            <video
              ref={video}
              muted
              playsInline
              autoPlay
              className={cn(
                "absolute inset-0 size-full object-cover",
                front && "-scale-x-100",
                (!ready || finished) && "invisible"
              )}
            />
            {ready && !finished && (
              <div
                aria-hidden
                className="pointer-events-none absolute inset-4 flex justify-between text-primary"
              >
                <span className="size-6 border-t-2 border-l-2" />
                <span className="size-6 border-t-2 border-r-2" />
              </div>
            )}
            {(!ready || finished || error) && (
              <div
                role="status"
                className="relative flex flex-1 flex-col items-center justify-center gap-3 p-4 text-center text-sm"
              >
                {finished ? (
                  <Check className="size-10 text-primary" />
                ) : error ? (
                  <>
                    <CameraOff className="size-7" />
                    <p>{t("cameraError")}</p>
                    <Button variant="outline" onClick={() => restart(false)}>
                      {t("retry")}
                    </Button>
                  </>
                ) : (
                  <LoaderCircle
                    className="animate-spin"
                    aria-label={t("loading")}
                  />
                )}
              </div>
            )}
            <div className="relative bg-gradient-to-t from-black/95 via-black/75 to-transparent px-4 pt-10 pb-3 text-white [&_.text-muted-foreground]:text-white/85 [&_svg]:text-white">
              {details}
            </div>
          </div>
        </section>
        {permission && <div className="flex justify-center">{permission}</div>}
      </div>
      <Button
        className="h-12 w-full shrink-0"
        disabled={!enabled || busy || !ready || finished}
        onClick={capture}
      >
        {busy ? (
          <LoaderCircle className="animate-spin" />
        ) : finished ? (
          <Check />
        ) : (
          <Camera />
        )}
        {finished ? t("photoDone") : t("photoPunch", { number: index + 1 })}
      </Button>
    </>
  )
}
