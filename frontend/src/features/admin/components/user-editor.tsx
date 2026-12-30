import { useState, type SubmitEvent } from "react"
import { Check, Lock, LockOpen, X } from "lucide-react"
import { useTranslation } from "react-i18next"
import { ConfirmDialog } from "@/components/shared/confirm-dialog"
import { Button } from "@/components/ui/button"
import { Field, FieldLabel } from "@/components/ui/field"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { toast } from "@/components/ui/sonner"
import { adminErrorKey } from "../admin-error"
import {
  canWorkInField,
  eligibleManagers,
  shiftsOf,
  type AssignmentOptions,
} from "../assignment"
import { useChangeUser, type ManagedUser } from "../api/users"

export function UserEditor({
  user,
  options,
  isSelf,
}: {
  user: ManagedUser
  options: AssignmentOptions
  isSelf: boolean
}) {
  const { t } = useTranslation("admin")
  const change = useChangeUser()
  const [positionId, setPositionId] = useState(user.position.id)
  const [managerId, setManagerId] = useState(user.manager?.id ?? "")
  const [projectId, setProjectId] = useState(user.project.id)
  const [shiftId, setShiftId] = useState(user.shift.id)
  const [workMode, setWorkMode] = useState<string>(user.workMode)

  const managers = eligibleManagers(options, positionId, user.id)
  const fieldAllowed = canWorkInField(options, positionId)
  const awaitsAdmin = user.status === "PENDING" && !user.manager
  const lockReason = isSelf
    ? t("errors.CANNOT_LOCK_SELF")
    : user.pendingApprovals
      ? t("users.pendingApprovals", { count: user.pendingApprovals })
      : ""

  function run(action: "lock" | "unlock" | "activate" | "reject") {
    change.mutate(
      { action, id: user.id },
      {
        onSuccess: () => toast.success(t(`users.done.${action}`)),
        onError: (error) => toast.error(t(adminErrorKey(error))),
      }
    )
  }

  function save(event: SubmitEvent) {
    event.preventDefault()
    change.mutate(
      {
        action: "assignment",
        id: user.id,
        data: {
          positionId,
          managerId: managerId || null,
          projectId,
          shiftId,
          workMode,
        },
      },
      {
        onSuccess: () => toast.success(t("users.done.assignment")),
        onError: (error) => toast.error(t(adminErrorKey(error))),
      }
    )
  }

  const fields = [
    {
      key: "position",
      value: positionId,
      items: options.positions,
      onChange: (id: string) => {
        setPositionId(id)
        // Managers depend on the level, so an unsuitable choice is cleared.
        if (
          !eligibleManagers(options, id, user.id).some(
            (manager) => manager.id === managerId
          )
        )
          setManagerId("")
        if (!canWorkInField(options, id)) setWorkMode("OFFICE")
      },
    },
    {
      key: "manager",
      value: managerId,
      items: [
        { id: "", name: t("users.noManager") },
        ...managers,
        // A locked manager is no longer an option but is still assigned.
        ...(user.manager &&
        user.manager.id === managerId &&
        !managers.some(({ id }) => id === managerId)
          ? [user.manager]
          : []),
      ],
      onChange: setManagerId,
    },
    {
      key: "project",
      value: projectId,
      items: options.projects,
      onChange: (id: string) => {
        setProjectId(id)
        setShiftId(shiftsOf(options, id)[0]?.id ?? "")
      },
    },
    {
      key: "shift",
      value: shiftId,
      items: shiftsOf(options, projectId).map((shift) => ({
        id: shift.id,
        name: `${shift.name} (${shift.startTime.slice(0, 5)}–${shift.endTime.slice(0, 5)})`,
      })),
      onChange: setShiftId,
    },
    {
      key: "workMode",
      value: workMode,
      items: (fieldAllowed ? ["OFFICE", "FIELD"] : ["OFFICE"]).map((mode) => ({
        id: mode,
        name: t(`values.${mode as "OFFICE" | "FIELD"}`),
      })),
      onChange: setWorkMode,
    },
  ] as const

  return (
    <div className="grid gap-4 border-t p-4">
      <p className="text-sm text-muted-foreground">
        {t(`values.${user.role}`)}
        {user.phoneNumber && " · " + user.phoneNumber}
      </p>
      {user.role !== "ADMIN" && (
        <form onSubmit={save} className="grid gap-4">
          <fieldset
            disabled={change.isPending}
            className="grid min-w-0 gap-4 sm:grid-cols-2 lg:grid-cols-3"
          >
            {fields.map(({ key, value, items, onChange }) => {
              const id = `${key}-${user.id}`
              return (
                <Field key={key}>
                  <FieldLabel htmlFor={id}>{t(`fields.${key}`)}</FieldLabel>
                  <NativeSelect
                    id={id}
                    className="w-full [&_select]:h-10"
                    value={value}
                    required={key !== "manager"}
                    onChange={(event) => onChange(event.target.value)}
                  >
                    {items.map((item) => (
                      <NativeSelectOption key={item.id} value={item.id}>
                        {item.name}
                      </NativeSelectOption>
                    ))}
                  </NativeSelect>
                </Field>
              )
            })}
          </fieldset>
          <p className="text-sm text-muted-foreground">
            {t("users.assignmentHint")}
          </p>
          <Button
            type="submit"
            className="h-10 sm:justify-self-end sm:px-8"
            disabled={change.isPending}
          >
            {t("save")}
          </Button>
        </form>
      )}
      {user.status === "ACTIVE" && (
        <div className="grid gap-2 border-t pt-4">
          {lockReason && (
            <p className="text-sm text-muted-foreground">{lockReason}</p>
          )}
          <ConfirmDialog
            title={t("users.lock")}
            description={t("users.lockConfirm", { name: user.fullName })}
            destructive
            onConfirm={() => run("lock")}
            trigger={
              <Button
                variant="outline"
                className="h-10 text-destructive sm:justify-self-start"
                disabled={change.isPending || !!lockReason}
              >
                <Lock />
                {t("users.lock")}
              </Button>
            }
          />
        </div>
      )}
      {user.status === "LOCKED" && (
        <div className="grid border-t pt-4">
          <ConfirmDialog
            title={t("users.unlock")}
            description={t("users.unlockConfirm", { name: user.fullName })}
            onConfirm={() => run("unlock")}
            trigger={
              <Button
                variant="outline"
                className="h-10 sm:justify-self-start"
                disabled={change.isPending}
              >
                <LockOpen />
                {t("users.unlock")}
              </Button>
            }
          />
        </div>
      )}
      {user.status === "PENDING" && (
        <div className="grid gap-3 border-t pt-4">
          {awaitsAdmin ? (
            <div className="grid grid-cols-2 gap-3 sm:w-80">
              <ConfirmDialog
                title={t("users.reject")}
                description={t("users.rejectConfirm", { name: user.fullName })}
                destructive
                onConfirm={() => run("reject")}
                trigger={
                  <Button
                    variant="outline"
                    className="h-10 text-destructive"
                    disabled={change.isPending}
                  >
                    <X />
                    {t("users.reject")}
                  </Button>
                }
              />
              <ConfirmDialog
                title={t("users.activate")}
                description={t("users.activateConfirm", {
                  name: user.fullName,
                })}
                onConfirm={() => run("activate")}
                trigger={
                  <Button className="h-10" disabled={change.isPending}>
                    <Check />
                    {t("users.activate")}
                  </Button>
                }
              />
            </div>
          ) : (
            <p className="text-sm text-muted-foreground">
              {t("users.awaitsManager", { name: user.manager?.name })}
            </p>
          )}
        </div>
      )}
    </div>
  )
}
