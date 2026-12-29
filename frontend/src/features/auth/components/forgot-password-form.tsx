import { useEffect, useState } from "react"
import { useTranslation } from "react-i18next"
import { useNavigate } from "react-router"
import { KeyRound, Mail } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Field, FieldLabel } from "@/components/ui/field"
import {
  InputGroup,
  InputGroupAddon,
  InputGroupInput,
} from "@/components/ui/input-group"
import { toast } from "@/components/ui/sonner"
import {
  resetErrorKey,
  resetPassword,
  sendResetCode,
} from "../api/reset-password"
import { AuthFormLink } from "./auth-form-link"
import { PasswordField } from "./signup-form"

// Matches the delay between two codes on the server.
const RESEND_SECONDS = 60

export function ForgotPasswordForm({ defaultEmail }: { defaultEmail: string }) {
  const { t } = useTranslation("auth", { keyPrefix: "reset" })
  const { t: tSignup } = useTranslation("auth", { keyPrefix: "signup" })
  const navigate = useNavigate()
  const [email, setEmail] = useState(defaultEmail)
  const [sent, setSent] = useState(false)
  const [pending, setPending] = useState(false)
  const [wait, setWait] = useState(0)

  useEffect(() => {
    if (!wait) return
    const timer = setTimeout(() => setWait(wait - 1), 1000)
    return () => clearTimeout(timer)
  }, [wait])

  async function run(action: () => Promise<void>) {
    setPending(true)
    try {
      await action()
    } catch (error) {
      toast.error(t(resetErrorKey(error)))
    } finally {
      setPending(false)
    }
  }

  function sendCode() {
    return run(async () => {
      await sendResetCode(email.trim())
      setSent(true)
      setWait(RESEND_SECONDS)
      toast.success(t("sent"))
    })
  }

  return (
    <form
      className="auth-form"
      onInput={(event) =>
        event.currentTarget
          .querySelector<HTMLInputElement>("#confirmPassword")
          ?.setCustomValidity("")
      }
      onSubmit={(event) => {
        event.preventDefault()
        if (pending) return
        if (!sent) return void sendCode()

        const form = event.currentTarget
        const confirmation =
          form.querySelector<HTMLInputElement>("#confirmPassword")!
        const data = new FormData(form)
        const password = String(data.get("password"))
        if (confirmation.value !== password) {
          confirmation.setCustomValidity(tSignup("passwordMismatch"))
          confirmation.reportValidity()
          return
        }
        void run(async () => {
          await resetPassword(email.trim(), String(data.get("code")), password)
          toast.success(t("success"))
          void navigate("/login", { replace: true })
        })
      }}
    >
      <div className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center gap-6">
        <div className="grid gap-2 text-center">
          <h1 className="text-2xl font-semibold">{t("title")}</h1>
          <p className="text-sm text-muted-foreground">
            {t(sent ? "codeHint" : "emailHint")}
          </p>
        </div>
        <fieldset inert={pending} className="flex min-w-0 flex-col gap-4">
          <Field className="gap-1.5">
            <FieldLabel htmlFor="email">{tSignup("email")}</FieldLabel>
            <InputGroup className="h-11">
              <InputGroupInput
                id="email"
                type="email"
                autoComplete="email"
                maxLength={254}
                value={email}
                onChange={(event) => {
                  setEmail(event.target.value)
                  setSent(false)
                  setWait(0)
                }}
                required
              />
              <InputGroupAddon>
                <Mail />
              </InputGroupAddon>
            </InputGroup>
          </Field>
          {sent && (
            <>
              <Field className="gap-1.5">
                <FieldLabel htmlFor="code">{t("code")}</FieldLabel>
                <InputGroup className="h-11">
                  <InputGroupInput
                    id="code"
                    name="code"
                    inputMode="numeric"
                    autoComplete="one-time-code"
                    pattern="[0-9]{6}"
                    maxLength={6}
                    title={t("codeFormat")}
                    placeholder={t("codeFormat")}
                    required
                    autoFocus
                  />
                  <InputGroupAddon>
                    <KeyRound />
                  </InputGroupAddon>
                </InputGroup>
              </Field>
              <PasswordField />
              <PasswordField confirm />
            </>
          )}
        </fieldset>
        <div className="grid gap-2">
          <Button
            type="submit"
            aria-disabled={pending}
            size="lg"
            className="h-11"
          >
            {t(pending ? "pending" : sent ? "submit" : "send")}
          </Button>
          {sent && (
            <Button
              type="button"
              variant="ghost"
              className="h-11"
              disabled={pending || wait > 0}
              onClick={() => void sendCode()}
            >
              {wait ? t("resendIn", { seconds: wait }) : t("resend")}
            </Button>
          )}
        </div>
      </div>
      <AuthFormLink to="/login" disabled={pending} />
    </form>
  )
}
