import { useTranslation } from "react-i18next"
import { Link } from "react-router"

export function AuthFormLink({
  to,
  disabled,
}: {
  to: "/login" | "/signup"
  disabled: boolean
}) {
  const { t } = useTranslation("auth")
  return (
    <p
      inert={disabled}
      className="text-center text-sm text-muted-foreground inert:invisible"
    >
      {to === "/login" ? t("signup.hasAccount") : t("login.noAccount")}{" "}
      <Link
        to={to}
        className="font-semibold text-primary hover:opacity-80 dark:text-[color-mix(in_oklch,var(--primary),var(--foreground)_55%)]"
      >
        {to === "/login" ? t("login.title") : t("signup.title")}
      </Link>
    </p>
  )
}
