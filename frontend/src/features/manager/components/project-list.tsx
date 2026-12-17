import { useEffect, useState } from "react"
import { FolderOpen, Plus, RotateCcw, Search, SearchX } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Link } from "react-router"
import { Button } from "@/components/ui/button"
import { useProjects, type Project, type ProjectTag } from "../api/get-projects"
import { ProjectCard } from "./project-card"

const filters = ["all", "active", "upcoming", "ended"] as const

function statusOf(project: Project, today: string) {
  if (project.startDate > today) return "upcoming"
  if (project.endDate && project.endDate < today) return "ended"
  return "active"
}

export function ProjectList({ managerId }: { managerId?: string }) {
  const { t } = useTranslation("common")
  const [tag, setTag] = useState<ProjectTag>("all")
  const [search, setSearch] = useState("")
  const [keyword, setKeyword] = useState("")
  const {
    data: projects = [],
    isPending,
    isError,
    refetch,
  } = useProjects(keyword, tag)
  const filtered = tag !== "all" || keyword !== ""
  const today = new Intl.DateTimeFormat("sv-SE", {
    timeZone: "Asia/Ho_Chi_Minh",
  }).format(new Date())

  useEffect(() => {
    const timer = setTimeout(() => setKeyword(search.trim()), 300)
    return () => clearTimeout(timer)
  }, [search])

  return (
    <>
      <div className="grid gap-3 sm:grid-cols-[1fr_auto]">
        <Button
          nativeButton={false}
          render={<Link to="/manager/projects/new" />}
          className="h-12 px-6 text-base font-semibold sm:order-last"
        >
          <Plus />
          {t("manager.create.title")}
        </Button>
        <label className="flex items-center gap-3 border bg-muted px-3 focus-within:ring-2 focus-within:ring-ring">
          <Search className="size-4 text-muted-foreground" aria-hidden />
          <input
            type="search"
            className="h-11 min-w-0 flex-1 bg-transparent outline-none placeholder:text-muted-foreground"
            aria-label={t("manager.list.search")}
            placeholder={t("manager.list.search")}
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </label>
      </div>
      <div
        role="group"
        aria-label={t("manager.list.status")}
        className="grid grid-cols-4 gap-1 border bg-card p-1 sm:w-lg"
      >
        {filters.map((key) => (
          <button
            key={key}
            aria-pressed={key === tag}
            className="min-h-10 cursor-pointer text-xs font-medium text-muted-foreground hover:bg-muted hover:text-foreground aria-pressed:bg-primary aria-pressed:text-primary-foreground min-[400px]:text-sm"
            onClick={() => setTag(key)}
          >
            {t(`manager.list.${key}`)}
            {key === "all" &&
              !filtered &&
              !isPending &&
              !isError &&
              " (" + projects.length + ")"}
          </button>
        ))}
      </div>
      <section>
        <div className="mb-3 flex items-center justify-between text-sm text-muted-foreground">
          <h2 className="font-medium">{t("manager.list.title")}</h2>
          <span aria-live="polite" className="tabular-nums">
            {!isPending &&
              !isError &&
              t("manager.list.count", { count: projects.length })}
          </span>
        </div>
        {isPending ? (
          <p role="status">{t("manager.list.loading")}</p>
        ) : isError ? (
          <div
            role="alert"
            className="grid justify-items-center gap-3 border p-6"
          >
            {t("manager.list.failed")}
            <Button onClick={() => void refetch()}>
              {t("manager.list.retry")}
            </Button>
          </div>
        ) : projects.length ? (
          <div className="grid items-start gap-3 md:grid-cols-2 md:gap-5 xl:grid-cols-3">
            {projects.map((project) => (
              <ProjectCard
                key={project.id}
                project={project}
                canManage={!!managerId && managerId === project.createdById}
                status={statusOf(project, today)}
              />
            ))}
          </div>
        ) : (
          <div className="flex flex-col items-center border-t px-4 py-12 text-center sm:py-20">
            <div className="mb-4 grid size-14 place-items-center rounded-full bg-muted text-muted-foreground">
              {filtered ? (
                <SearchX aria-hidden className="size-7" />
              ) : (
                <FolderOpen aria-hidden className="size-7" />
              )}
            </div>
            <h3 className="text-lg font-semibold">
              {t(filtered ? "manager.list.noMatch" : "manager.list.empty")}
            </h3>
            {filtered && (
              <>
                <p className="mt-1 text-sm text-muted-foreground">
                  {t("manager.list.filterHint")}
                </p>
                <Button
                  variant="outline"
                  className="mt-5 h-10"
                  onClick={() => {
                    setSearch("")
                    setKeyword("")
                    setTag("all")
                  }}
                >
                  <RotateCcw />
                  {t("manager.list.reset")}
                </Button>
              </>
            )}
          </div>
        )}
      </section>
    </>
  )
}
