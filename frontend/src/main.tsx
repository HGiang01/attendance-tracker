import { QueryClient, QueryClientProvider } from "@tanstack/react-query"
import { StrictMode } from "react"
import { createRoot } from "react-dom/client"

import "./index.css"
import "@/lib/i18n"
import { AppRouter } from "@/app/app-router"
import { useTheme } from "@/hooks/use-theme"
import { ThemeProvider } from "@/app/providers/theme-provider"
import { Toaster } from "@/components/ui/sonner"

const queryClient = new QueryClient()

function AppToaster() {
  const { theme } = useTheme()
  return <Toaster theme={theme} position="top-center" closeButton />
}

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <ThemeProvider>
      <QueryClientProvider client={queryClient}>
        <AppRouter />
      </QueryClientProvider>
      <AppToaster />
    </ThemeProvider>
  </StrictMode>
)
