import { StrictMode } from "react"
import { createRoot } from "react-dom/client"

import "./index.css"
import "@/lib/i18n"
import { AppRouter } from "@/app/app-router"
import { ThemeProvider, useTheme } from "@/app/providers/theme-provider"
import { Toaster } from "@/components/ui/sonner"

function AppToaster() {
  const { theme } = useTheme()
  return <Toaster theme={theme} position="top-center" closeButton />
}

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <ThemeProvider>
      <AppRouter />
      <AppToaster />
    </ThemeProvider>
  </StrictMode>
)
