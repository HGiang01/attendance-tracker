import { createContext, useContext } from "react"

export type ResolvedTheme = "dark" | "light"
export type Theme = ResolvedTheme | "system"

export const ThemeProviderContext = createContext<
  | {
      theme: Theme
      resolvedTheme: ResolvedTheme
      setTheme: (theme: Theme) => void
    }
  | undefined
>(undefined)

export function useTheme() {
  const context = useContext(ThemeProviderContext)
  if (!context) throw new Error("useTheme must be used within a ThemeProvider")
  return context
}
