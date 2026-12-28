import type { ReactNode } from "react"
import { ShieldCheck } from "lucide-react"
import { PrivacyLink } from "./privacy-link"

export function ConsentCard({
  title,
  subtitle,
  text,
  children,
}: {
  title: string
  subtitle: string
  text: string
  children: ReactNode
}) {
  return (
    <section className="m-auto w-full max-w-110 border bg-card p-4 text-card-foreground">
      <header className="flex items-start gap-3 border-b pb-3">
        <span className="grid size-9 shrink-0 place-items-center bg-primary text-primary-foreground">
          <ShieldCheck aria-hidden className="size-5" />
        </span>
        <div className="min-w-0">
          <h1 className="text-lg leading-6 font-semibold">{title}</h1>
          <p className="text-[0.8125rem] text-muted-foreground">
            {subtitle} • DiG Trần Vương
          </p>
        </div>
      </header>
      <div className="grid justify-items-start gap-2 py-3 text-sm">
        <p className="text-pretty">{text}</p>
        <PrivacyLink />
      </div>
      <footer className="grid grid-cols-2 gap-2 border-t pt-3 [&>*]:h-auto [&>*]:min-h-10 [&>*]:py-2 [&>*]:whitespace-normal">
        {children}
      </footer>
    </section>
  )
}
