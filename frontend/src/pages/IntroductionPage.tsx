import { SiteHeader } from "@/components/shared/SiteHeader"
import { Introduction } from "@/features/introduction"

export function IntroductionPage() {
  return (
    <div className="mx-auto flex min-h-svh max-w-6xl flex-col px-5 py-6 sm:px-8">
      <title>DiG Trần Vương</title>
      <SiteHeader />
      <Introduction />
    </div>
  )
}
