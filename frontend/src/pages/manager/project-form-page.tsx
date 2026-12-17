import { ArrowLeft } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Link, useParams } from "react-router"
import { SiteMenu } from "@/components/shared/site-menu"
import { Button } from "@/components/ui/button"
import { ProjectForm, ProjectEditor } from "@/features/manager"

export function ProjectFormPage() {
  const { t } = useTranslation("common")
  const { id } = useParams()
  const title = t(id ? "manager.edit.title" : "manager.create.title")
  return (
    <main className="site-page h-dvh gap-0 overflow-hidden py-0 sm:gap-0 sm:py-0">
      <title>{title} | DiG Trần Vương</title>
      <header className="flex shrink-0 items-center gap-3 border-b py-3">
        <Button
          nativeButton={false}
          render={<Link to="/manager/projects" />}
          variant="outline"
          size="icon"
          aria-label={t("back")}
        >
          <ArrowLeft />
        </Button>
        <h1 className="flex-1 text-lg font-bold sm:text-xl">{title}</h1>
        <SiteMenu />
      </header>
      {id ? <ProjectEditor key={id} id={id} /> : <ProjectForm />}
    </main>
  )
}
