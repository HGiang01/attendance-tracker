import { useCallback, useState } from "react"
import { ChevronDown } from "lucide-react"
import { useTranslation } from "react-i18next"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { cn } from "@/lib/utils"
import {
  useAssignmentOptions,
  useManagedUsers,
  userStatuses,
  type UserFilters,
} from "../api/users"
import { LoadState } from "./load-state"
import { Pagination } from "./pagination"
import { SearchField } from "./search-field"
import { UserEditor } from "./user-editor"

export function UserList({ adminId }: { adminId: string }) {
  const { t } = useTranslation("admin")
  const [filters, setFilters] = useState<UserFilters>({
    search: "",
    projectId: "",
    positionId: "",
    status: "",
    page: 0,
  })
  const [openId, setOpenId] = useState("")
  const users = useManagedUsers(filters)
  const options = useAssignmentOptions()

  // Keeps the page when the search has not changed, such as on the first render.
  const search = useCallback(
    (keyword: string) =>
      setFilters((current) =>
        current.search === keyword
          ? current
          : { ...current, search: keyword, page: 0 }
      ),
    []
  )
  const selects = [
    {
      key: "projectId",
      all: t("users.allProjects"),
      items: options.data?.projects ?? [],
    },
    {
      key: "positionId",
      all: t("users.allPositions"),
      items: options.data?.positions ?? [],
    },
    {
      key: "status",
      all: t("users.allStatuses"),
      items: userStatuses.map((status) => ({
        id: status,
        name: t(`values.${status}`),
      })),
    },
  ] as const

  return (
    <>
      <div className="grid gap-3 md:grid-cols-4">
        <SearchField label={t("users.search")} onSearch={search} />
        {selects.map(({ key, all, items }) => (
          <NativeSelect
            key={key}
            aria-label={all}
            className="w-full [&_select]:h-10"
            value={filters[key]}
            onChange={(event) =>
              setFilters({ ...filters, [key]: event.target.value, page: 0 })
            }
          >
            <NativeSelectOption value="">{all}</NativeSelectOption>
            {items.map(({ id, name }) => (
              <NativeSelectOption key={id} value={id}>
                {name}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        ))}
      </div>
      {!users.data ? (
        <LoadState
          failed={users.isError}
          onRetry={() => void users.refetch()}
        />
      ) : (
        <>
          <p aria-live="polite" className="text-sm text-muted-foreground">
            {t("users.count", { count: users.data.total })}
          </p>
          <ul className="grid gap-3">
            {users.data.items.map((user) => {
              const open = openId === user.id
              return (
                <li key={user.id} className="min-w-0 border bg-card">
                  <button
                    type="button"
                    aria-expanded={open}
                    className="flex min-h-10 w-full cursor-pointer items-center gap-3 p-4 text-left hover:bg-muted"
                    onClick={() => setOpenId(open ? "" : user.id)}
                  >
                    <span className="grid min-w-0 flex-1 gap-1 wrap-anywhere sm:grid-cols-3 sm:items-center sm:gap-4">
                      <span>
                        <span className="block font-semibold">
                          {user.fullName}
                        </span>
                        <span className="text-sm text-muted-foreground">
                          {user.email}
                        </span>
                      </span>
                      <span className="text-sm">
                        {user.position.name}
                        <span className="block text-muted-foreground">
                          {user.project.name}
                        </span>
                      </span>
                      <span>
                        <span
                          className={cn(
                            "inline-block px-2 py-0.5 text-xs font-semibold",
                            user.status === "ACTIVE" &&
                              "bg-primary text-primary-foreground",
                            user.status === "PENDING" &&
                              "bg-secondary text-secondary-foreground",
                            user.status === "LOCKED" &&
                              "border border-destructive text-destructive"
                          )}
                        >
                          {t(`values.${user.status}`)}
                        </span>
                      </span>
                    </span>
                    <ChevronDown
                      aria-hidden
                      className={cn("size-5 shrink-0", open && "rotate-180")}
                    />
                  </button>
                  {open &&
                    (options.data ? (
                      <UserEditor
                        // Start from the saved values after a change.
                        key={JSON.stringify(user)}
                        user={user}
                        options={options.data}
                        isSelf={user.id === adminId}
                      />
                    ) : (
                      <div className="border-t p-4">
                        <LoadState
                          failed={options.isError}
                          onRetry={() => void options.refetch()}
                        />
                      </div>
                    ))}
                </li>
              )
            })}
          </ul>
          <Pagination
            page={filters.page}
            total={users.data.total}
            pageSize={users.data.pageSize}
            onChange={(page) => setFilters({ ...filters, page })}
          />
        </>
      )}
    </>
  )
}
