import { CircleHelp, Languages, Menu, Moon, Sun, UserRound } from "lucide-react"
import { useTranslation } from "react-i18next"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/sonner"
import { useTheme } from "@/hooks/use-theme"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuSub,
  DropdownMenuSubContent,
  DropdownMenuSubTrigger,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"

const menuItemClass = "min-h-10 gap-2 px-2.5 text-[15px]"
const optionClass = "min-h-10 pl-2.5 text-[15px]"

export function SiteMenu() {
  const { t, i18n } = useTranslation("common")
  const { resolvedTheme, setTheme } = useTheme()

  function showComingSoon() {
    toast.info(t("comingSoon"))
  }

  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        render={<Button variant="outline" size="icon" className="size-10" />}
        aria-label={t("menu")}
      >
        <Menu className="size-5" />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-56">
        <DropdownMenuGroup>
          <DropdownMenuItem className={menuItemClass} onClick={showComingSoon}>
            <UserRound className="size-4.5" />
            {t("account")}
          </DropdownMenuItem>
          <DropdownMenuSub>
            <DropdownMenuSubTrigger className={menuItemClass}>
              <Languages className="size-4.5" />
              {t("language")}
            </DropdownMenuSubTrigger>
            <DropdownMenuSubContent className="min-w-30">
              <DropdownMenuRadioGroup
                value={i18n.resolvedLanguage ?? i18n.language}
                onValueChange={(value) => void i18n.changeLanguage(value)}
              >
                <DropdownMenuRadioItem
                  className={optionClass}
                  value="vi"
                  lang="vi"
                >
                  Tiếng Việt
                </DropdownMenuRadioItem>
                <DropdownMenuRadioItem
                  className={optionClass}
                  value="en"
                  lang="en"
                >
                  English
                </DropdownMenuRadioItem>
              </DropdownMenuRadioGroup>
            </DropdownMenuSubContent>
          </DropdownMenuSub>
          <DropdownMenuSub>
            <DropdownMenuSubTrigger className={menuItemClass}>
              {resolvedTheme === "dark" ? (
                <Moon className="size-4.5" />
              ) : (
                <Sun className="size-4.5" />
              )}
              {t("theme")}
            </DropdownMenuSubTrigger>
            <DropdownMenuSubContent className="min-w-30">
              <DropdownMenuRadioGroup
                value={resolvedTheme}
                onValueChange={(value) => {
                  if (value === "light" || value === "dark") setTheme(value)
                }}
              >
                <DropdownMenuRadioItem className={optionClass} value="light">
                  {t("light")}
                </DropdownMenuRadioItem>
                <DropdownMenuRadioItem className={optionClass} value="dark">
                  {t("dark")}
                </DropdownMenuRadioItem>
              </DropdownMenuRadioGroup>
            </DropdownMenuSubContent>
          </DropdownMenuSub>
          <DropdownMenuItem className={menuItemClass} onClick={showComingSoon}>
            <CircleHelp className="size-4.5" />
            {t("help")}
          </DropdownMenuItem>
        </DropdownMenuGroup>
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
