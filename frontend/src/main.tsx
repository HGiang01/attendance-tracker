import { StrictMode } from "react"
import { createRoot } from "react-dom/client"

import "./index.css"
import "@/lib/i18n"
import { AppRouter } from "@/app/AppRouter"
import { ThemeProvider } from "@/app/providers/ThemeProvider"
import { Toaster } from "@/components/ui/toast"

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <ThemeProvider>
      <Toaster>
        <AppRouter />
      </Toaster>
    </ThemeProvider>
  </StrictMode>
)
