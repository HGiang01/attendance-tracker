import { useEffect, useState } from "react"
import { Plus, RotateCcw, Search } from "lucide-react"
import { useTranslation } from "react-i18next"
import { TooltipProvider } from "@/components/ui/tooltip"
import { Button } from "@/components/ui/button"
import {
  InputGroup,
  InputGroupAddon,
  InputGroupInput,
} from "@/components/ui/input-group"
import { useForms } from "../api/get-forms"
import { FormCard } from "./form-card"
import { FormDialog, type CatalogAction } from "./form-dialog"

export function FormCatalog({ canEdit }: { canEdit: boolean }) {
  const label = useTranslation("common", { keyPrefix: "manager.catalog" }).t
  const [search, setSearch] = useState("")
  const [keyword, setKeyword] = useState("")
  const [action, setAction] = useState<CatalogAction>()
  useEffect(() => {
    const timer = setTimeout(() => setKeyword(search.trim()), 300)
    return () => clearTimeout(timer)
  }, [search])
  const { data = [], isPending, isError, refetch } = useForms(true, keyword)
  const missing = data.filter((item) => !item.configured).length

  return (
    <div className="mx-auto grid w-full max-w-6xl min-w-0 gap-4 pb-6">
      <div className="flex flex-wrap items-center gap-3">
        <InputGroup className="h-10 w-full sm:w-auto sm:flex-1">
          <InputGroupInput
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            aria-label={label("search")}
            placeholder={label("search")}
          />
          <InputGroupAddon>
            <Search aria-hidden />
          </InputGroupAddon>
        </InputGroup>
        {canEdit && (
          <Button
            className="h-10"
            onClick={() => setAction({ kind: "create" })}
          >
            <Plus data-icon="inline-start" />
            {label("create")}
          </Button>
        )}
      </div>
      {isPending ? (
        <p role="status">{label("loading")}</p>
      ) : isError ? (
        <div role="alert" className="grid justify-items-center gap-3 py-10">
          {label("loadError")}
          <Button className="h-10 px-4" variant="outline" onClick={() => void refetch()}>
            <RotateCcw data-icon="inline-start" />
            {label("retry")}
          </Button>
        </div>
      ) : (
        <>
          <p aria-live="polite" className="text-sm text-muted-foreground">
            {label("summary", { total: data.length, missing })}
          </p>
          {data.length === 0 ? (
            <p className="border border-dashed p-8 text-center text-muted-foreground">
              {label(keyword ? "noResults" : "empty")}
            </p>
          ) : (
            <TooltipProvider delay={200}>
              <div className="grid min-w-0 gap-4 md:grid-cols-2 xl:grid-cols-3">
                {data.map((item) => (
                  <FormCard
                    key={item.id}
                    item={item}
                    canEdit={canEdit}
                    onAction={setAction}
                  />
                ))}
              </div>
            </TooltipProvider>
          )}
        </>
      )}
      {canEdit && action && (
        <FormDialog
          action={action}
          onClose={() => setAction(undefined)}
          onSaved={(saved) => {
            if (saved && action.kind !== "edit") {
              setSearch("")
              setKeyword("")
            }
            setAction(undefined)
          }}
        />
      )}
    </div>
  )
}
