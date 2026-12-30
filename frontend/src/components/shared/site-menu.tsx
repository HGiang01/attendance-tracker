import {
  BookOpen,
  CircleHelp,
  FileClock,
  Clock3,
  LayoutGrid,
  Languages,
  LogOut,
  Menu,
  Moon,
  Sun,
  UserRound,
} from "lucide-react"
import { useTranslation } from "react-i18next"
import { Link, useLocation } from "react-router"
import { Button } from "@/components/ui/button"
import { useTheme } from "@/hooks/use-theme"
import { useState } from "react"
import { logout, useUserStore } from "@/features/auth"
import { toast } from "@/components/ui/sonner"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuSeparator,
  DropdownMenuSub,
  DropdownMenuSubContent,
  DropdownMenuSubTrigger,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"

const menuItemClass = "relative min-h-10 gap-2 pr-2 pl-7 text-[15px]"
const submenuClass = `${menuItemClass} [&>svg:last-child]:absolute [&>svg:last-child]:left-1 [&>svg:last-child]:rotate-180`
const optionClass = "min-h-10 pl-2.5 text-[15px]"

export function SiteMenu() {
  const { t, i18n } = useTranslation(["common", "admin"])
  const { resolvedTheme, setTheme } = useTheme()
  const user = useUserStore((state) => state.user)
  const { pathname } = useLocation()
  const [loggingOut, setLoggingOut] = useState(false)

  async function handleLogout() {
    setLoggingOut(true)
    try {
      await logout()
    } catch {
      setLoggingOut(false)
      toast.error(t("logoutFailed"))
    }
  }

  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        render={<Button variant="outline" size="icon" className="size-10" />}
        aria-label={t("menu")}
      >
        <Menu className="size-5" />
      </DropdownMenuTrigger>
      <DropdownMenuContent
        align="end"
        className="w-[clamp(9.5rem,calc(100vw-10.75rem),14rem)]"
      >
        <DropdownMenuGroup>
          {user && (
            <DropdownMenuItem
              className={menuItemClass}
              render={<Link to="/account" />}
            >
              <UserRound className="size-4.5" />
              {t("account")}
            </DropdownMenuItem>
          )}
          {user &&
            (user.positionLevel === 0 || user.positionLevel === 1) &&
            pathname !== "/requests" && (
              <DropdownMenuItem
                className={menuItemClass}
                render={<Link to="/requests" />}
              >
                <FileClock className="size-4.5" />
                {t("submission.section")}
              </DropdownMenuItem>
            )}
          {user?.isAttendanceRequired &&
            pathname !== "/" &&
            pathname !== "/attendance" && (
              <DropdownMenuItem
                className={menuItemClass}
                render={<Link to="/" />}
              >
                <Clock3 className="size-4.5" />
                {t("personalAttendance")}
              </DropdownMenuItem>
            )}
          {user?.role === "MANAGER" && pathname !== "/manager" && (
            <DropdownMenuItem
              className={menuItemClass}
              render={<Link to="/manager" />}
            >
              <LayoutGrid className="size-4.5" />
              {t("manager.title")}
            </DropdownMenuItem>
          )}
          {user?.role === "ADMIN" && pathname !== "/admin" && (
            <DropdownMenuItem
              className={menuItemClass}
              render={<Link to="/admin" />}
            >
              <LayoutGrid className="size-4.5" />
              {t("admin:title")}
            </DropdownMenuItem>
          )}
          <DropdownMenuSub>
            <DropdownMenuSubTrigger className={submenuClass}>
              <Languages className="size-4.5" />
              {t("language")}
            </DropdownMenuSubTrigger>
            <DropdownMenuSubContent
              side="left"
              sideOffset={6}
              alignOffset={-4}
              className="w-36"
            >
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
            <DropdownMenuSubTrigger className={submenuClass}>
              {resolvedTheme === "dark" ? (
                <Moon className="size-4.5" />
              ) : (
                <Sun className="size-4.5" />
              )}
              {t("theme")}
            </DropdownMenuSubTrigger>
            <DropdownMenuSubContent
              side="left"
              sideOffset={6}
              alignOffset={-4}
              className="w-36"
            >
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
          <DropdownMenuItem
            className={menuItemClass}
            render={<Link to="/guide" />}
          >
            <BookOpen className="size-4.5" />
            {t("guide")}
          </DropdownMenuItem>
          <DropdownMenuItem
            className={menuItemClass}
            render={<Link to="/help" />}
          >
            <CircleHelp className="size-4.5" />
            {t("help")}
          </DropdownMenuItem>
        </DropdownMenuGroup>
        {user && (
          <>
            <DropdownMenuSeparator />
            <DropdownMenuItem
              className={menuItemClass}
              variant="destructive"
              disabled={loggingOut}
              onClick={handleLogout}
            >
              <LogOut className="size-4.5" />
              {t(loggingOut ? "loggingOut" : "logout")}
            </DropdownMenuItem>
          </>
        )}
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
