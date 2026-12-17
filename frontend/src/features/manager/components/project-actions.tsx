import { useRef } from "react"
import { Pencil, Trash2 } from "lucide-react"
import { Link } from "react-router"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { projectError, useDeleteProject } from "../api/manage-project"

export function ProjectActions({ id, name }: { id: string; name: string }) {
  const { t } = useTranslation("common", { keyPrefix: "manager.edit" })
  const dialog = useRef<HTMLDialogElement>(null)
  const remove = useDeleteProject(id)

  function confirmDelete() {
    if (remove.isPending) return
    remove.mutate(undefined, {
      onSuccess: () => {
        dialog.current?.close()
        toast.success(t("deleted"))
      },
    })
  }

  return (
    <div className="mb-4 grid grid-cols-2 gap-2">
      <Button
        className="h-10"
        nativeButton={false}
        render={<Link to={"/manager/projects/" + id + "/edit"} />}
        variant="outline"
      >
        <Pencil />
        {t("edit")}
      </Button>
      <Button
        variant="outline"
        className="h-10 text-destructive"
        onClick={() => {
          remove.reset()
          dialog.current?.showModal()
        }}
      >
        <Trash2 />
        {t("delete")}
      </Button>
      <dialog
        ref={dialog}
        aria-labelledby={"delete-" + id}
        onCancel={(event) => {
          if (remove.isPending) event.preventDefault()
        }}
        className="fixed inset-0 m-auto w-[calc(100%-2rem)] max-w-sm border bg-card p-5 text-card-foreground shadow-xl backdrop:bg-black/60"
      >
        <h2 id={"delete-" + id} className="text-lg font-semibold">
          {t("confirm")}
        </h2>
        <p className="my-3 text-sm wrap-anywhere">{t("warning", { name })}</p>
        {remove.isError && (
          <p role="alert" className="mb-3 text-sm text-destructive">
            {t(projectError(remove.error))}
          </p>
        )}
        <div className="grid grid-cols-2 gap-2">
          <Button
            className="h-10"
            autoFocus
            variant="outline"
            disabled={remove.isPending}
            onClick={() => dialog.current?.close()}
          >
            {t("cancel")}
          </Button>
          <Button
            className="h-10 bg-destructive text-white hover:bg-destructive/90"
            disabled={remove.isPending}
            onClick={confirmDelete}
          >
            {t("delete")}
          </Button>
        </div>
      </dialog>
    </div>
  )
}
