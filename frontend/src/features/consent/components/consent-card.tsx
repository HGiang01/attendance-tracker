import type { ReactNode } from "react"
import { PrivacyLink } from "./privacy-link"

export function ConsentCard({
  title,
  text,
  children,
}: {
  title: string
  text: string
  children: ReactNode
}) {
  return (
    <section className="m-auto grid w-full max-w-lg gap-4 border bg-card p-5 text-card-foreground sm:p-6">
      <h1 className="text-xl font-bold">{title}</h1>
      <p className="text-sm leading-relaxed sm:text-base">
        {text} <PrivacyLink />
      </p>
      <div className="grid gap-3 sm:grid-cols-2 [&>*]:h-11 [&>*]:whitespace-normal">
        {children}
      </div>
    </section>
  )
}
