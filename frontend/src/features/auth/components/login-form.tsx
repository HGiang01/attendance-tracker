import { useState } from "react"
import { useTranslation } from "react-i18next"
import { Link, useNavigate } from "react-router"
import { toast } from "@/components/ui/sonner"
import { Eye, EyeOff, Lock, UserRound } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Field, FieldLabel } from "@/components/ui/field"
import {
  InputGroup,
  InputGroupAddon,
  InputGroupButton,
  InputGroupInput,
} from "@/components/ui/input-group"
import { login, loginErrorKey } from "../api/login"

export function LoginForm() {
  const { t } = useTranslation("auth")
  const navigate = useNavigate()
  const [visible, setVisible] = useState(false)
  const [pending, setPending] = useState(false)
  const [success, setSuccess] = useState(false)

  return (
    <form
      className="auth-form"
      onSubmit={async (event) => {
        event.preventDefault()
        if (pending || success) return
        const form = event.currentTarget
        const data = new FormData(form)
        setPending(true)
        try {
          await login(data)
          form.reset()
          setSuccess(true)
          void navigate("/", { replace: true })
        } catch (error) {
          toast.error(t(loginErrorKey(error)))
        } finally {
          setPending(false)
        }
      }}
    >
      <div className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center gap-6">
        <h1 className="text-center text-2xl font-semibold">
          {t("login.title")}
        </h1>
        <fieldset
          inert={pending || success}
          className="flex min-w-0 flex-col gap-4"
        >
          <Field className="gap-1.5">
            <FieldLabel htmlFor="account">{t("login.account")}</FieldLabel>
            <InputGroup className="h-11">
              <InputGroupInput
                id="account"
                name="account"
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                required
                pattern={String.raw`\s*(?:[0-9]{12}|[^\s@]+@[^\s@]+)\s*`}
                title={t("login.hint")}
                placeholder={t("login.hint")}
              />
              <InputGroupAddon>
                <UserRound />
              </InputGroupAddon>
            </InputGroup>
          </Field>
          <Field className="gap-1.5">
            <FieldLabel htmlFor="password">{t("signup.password")}</FieldLabel>
            <InputGroup className="h-11">
              <InputGroupInput
                id="password"
                name="password"
                type={visible ? "text" : "password"}
                autoComplete="current-password"
                placeholder={t("signup.placeholder")}
                required
              />
              <InputGroupAddon>
                <Lock />
              </InputGroupAddon>
              <InputGroupAddon align="inline-end">
                <InputGroupButton
                  type="button"
                  size="icon-sm"
                  aria-label={visible ? t("signup.hide") : t("signup.show")}
                  onClick={() => setVisible(!visible)}
                >
                  {visible ? <EyeOff /> : <Eye />}
                </InputGroupButton>
              </InputGroupAddon>
            </InputGroup>
          </Field>
        </fieldset>
        <div aria-live="polite" className="grid h-11">
          {success ? (
            <p role="status" className="self-center text-center font-medium">
              {t("login.success")}
            </p>
          ) : (
            <Button
              type="submit"
              aria-disabled={pending}
              size="lg"
              className="h-11 translate-y-0!"
            >
              {pending ? t("login.pending") : t("login.title")}
            </Button>
          )}
        </div>
      </div>
      <p
        inert={pending || success}
        className="text-center text-sm text-muted-foreground inert:invisible"
      >
        {t("login.noAccount")}{" "}
        <Link
          to="/signup"
          className="font-semibold text-primary hover:opacity-80 dark:text-[color-mix(in_oklch,var(--primary),var(--foreground)_55%)]"
        >
          {t("signup.title")}
        </Link>
      </p>
    </form>
  )
}
