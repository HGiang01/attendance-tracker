import { useState, type SubmitEvent } from "react"
import { ChevronDown, Plus, Trash2 } from "lucide-react"
import { useTranslation } from "react-i18next"
import { ConfirmDialog } from "@/components/shared/confirm-dialog"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { toast } from "@/components/ui/sonner"
import { cn } from "@/lib/utils"
import { adminErrorKey } from "../admin-error"
import {
  positionLevels,
  useChangePosition,
  usePositions,
  type Position,
} from "../api/positions"
import { LoadState } from "./load-state"

export function PositionList() {
  const { t } = useTranslation("admin")
  const positions = usePositions()

  if (!positions.data)
    return (
      <LoadState
        failed={positions.isError}
        onRetry={() => void positions.refetch()}
      />
    )

  return (
    <>
      <p className="text-sm text-muted-foreground">{t("positions.hint")}</p>
      <div className="grid flex-1 gap-3 sm:gap-5 lg:grid-cols-3">
        {positionLevels.map((level) => (
          <LevelColumn
            key={level}
            level={level}
            positions={positions.data.filter((item) => item.level === level)}
          />
        ))}
      </div>
    </>
  )
}

function LevelColumn({
  level,
  positions,
}: {
  level: Position["level"]
  positions: Position[]
}) {
  const { t } = useTranslation("admin")
  const change = useChangePosition()
  const [name, setName] = useState("")
  const [openId, setOpenId] = useState("")
  const title = t(`positions.levels.${level}.title`)

  function add(event: SubmitEvent) {
    event.preventDefault()
    change.mutate(
      { action: "create", name: name.trim(), level },
      {
        onSuccess: () => {
          setName("")
          toast.success(t("positions.done.create"))
        },
        onError: (error) => toast.error(t(adminErrorKey(error))),
      }
    )
  }

  return (
    <section
      aria-labelledby={"level-" + level}
      className="flex min-w-0 flex-col border bg-card"
    >
      <header className="grid gap-1 border-b p-4">
        <h2 id={"level-" + level} className="font-semibold">
          {title}
        </h2>
        <p className="text-sm text-muted-foreground">
          {t(`positions.levels.${level}.summary`)}
        </p>
      </header>
      {positions.length ? (
        <ul className="divide-y border-b">
          {positions.map((position) => {
            const open = openId === position.id
            return (
              <li key={position.id}>
                <button
                  type="button"
                  aria-expanded={open}
                  className="flex min-h-10 w-full cursor-pointer items-center gap-3 px-4 py-3 text-left hover:bg-muted"
                  onClick={() => setOpenId(open ? "" : position.id)}
                >
                  <span className="min-w-0 flex-1 font-medium wrap-anywhere">
                    {position.name}
                  </span>
                  <span className="shrink-0 text-sm text-muted-foreground">
                    {t("users.count", { count: position.userCount })}
                  </span>
                  <ChevronDown
                    aria-hidden
                    className={cn("size-5 shrink-0", open && "rotate-180")}
                  />
                </button>
                {open && (
                  <PositionEditor
                    position={position}
                    onDone={() => setOpenId("")}
                  />
                )}
              </li>
            )
          })}
        </ul>
      ) : (
        <p className="border-b p-4 text-sm text-muted-foreground">
          {t("positions.empty")}
        </p>
      )}
      <form onSubmit={add} className="mt-auto flex gap-2 p-4">
        <Input
          aria-label={t("positions.newName", { level: title })}
          placeholder={t("positions.name")}
          className="h-10 min-w-0"
          required
          pattern=".*\S.*"
          maxLength={255}
          value={name}
          onChange={(event) => setName(event.target.value)}
        />
        <Button type="submit" className="h-10" disabled={change.isPending}>
          <Plus />
          {t("positions.add")}
        </Button>
      </form>
    </section>
  )
}

function PositionEditor({
  position,
  onDone,
}: {
  position: Position
  onDone: () => void
}) {
  const { t } = useTranslation("admin")
  const change = useChangePosition()
  const [name, setName] = useState(position.name)

  function run(action: "rename" | "delete") {
    change.mutate(
      { action, id: position.id, name: name.trim() },
      {
        onSuccess: () => {
          toast.success(t(`positions.done.${action}`))
          onDone()
        },
        onError: (error) => toast.error(t(adminErrorKey(error))),
      }
    )
  }

  return (
    <form
      className="grid gap-3 px-4 pb-4"
      onSubmit={(event) => {
        event.preventDefault()
        run("rename")
      }}
    >
      <Input
        aria-label={t("positions.name")}
        className="h-10"
        required
        pattern=".*\S.*"
        maxLength={255}
        value={name}
        onChange={(event) => setName(event.target.value)}
      />
      {position.userCount > 0 && (
        <p className="text-sm text-muted-foreground">{t("positions.inUse")}</p>
      )}
      <div className="grid grid-cols-2 gap-2">
        <ConfirmDialog
          title={t("positions.delete")}
          description={t("positions.deleteConfirm", { name: position.name })}
          destructive
          onConfirm={() => run("delete")}
          trigger={
            <Button
              type="button"
              variant="outline"
              className="h-10 text-destructive"
              disabled={change.isPending || position.userCount > 0}
            >
              <Trash2 />
              {t("positions.delete")}
            </Button>
          }
        />
        <Button
          type="submit"
          className="h-10"
          disabled={change.isPending || name.trim() === position.name}
        >
          {t("save")}
        </Button>
      </div>
    </form>
  )
}
