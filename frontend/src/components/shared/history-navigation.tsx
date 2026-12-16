import { useTranslation } from "react-i18next"
import { ArrowLeft, ArrowRight } from "lucide-react"
import { useLocation, useNavigate } from "react-router"
import { Button } from "@/components/ui/button"

export function HistoryNavigation() {
  const { t } = useTranslation("common")
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const canGoBack = window.history.state?.idx > 0
  const canGoForward = window.navigation?.canGoForward

  return (
    <nav className="flex gap-1">
      <Button
        variant="outline"
        size="icon-lg"
        className="size-10"
        aria-label={t("back")}
        title={t("back")}
        onClick={() => {
          if (canGoBack) void navigate(-1)
          else
            void navigate(pathname === "/signup" ? "/login" : "/", {
              replace: true,
            })
        }}
      >
        <ArrowLeft className="size-5" />
      </Button>
      <Button
        variant="outline"
        size="icon-lg"
        className="size-10"
        aria-label={t("forward")}
        title={t("forward")}
        disabled={canGoForward === false}
        onClick={() => void navigate(1)}
      >
        <ArrowRight className="size-5" />
      </Button>
    </nav>
  )
}
