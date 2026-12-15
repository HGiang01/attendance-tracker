export function portalRedirect(pathname: string, role?: string) {
  if (pathname === "/") return role === "MANAGER" ? "/manager" : null
  if (!role) return "/login"
  return role === "MANAGER" ? null : "/"
}
