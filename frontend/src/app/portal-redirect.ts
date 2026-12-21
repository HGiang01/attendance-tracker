export function portalRedirect(pathname: string, role?: string) {
  if (/^\/(login|signup)\/*$/i.test(pathname)) {
    if (!role) return null
    return role === "MANAGER" ? "/manager" : "/"
  }
  if (pathname === "/") return role === "MANAGER" ? "/manager" : null
  if (!role) return "/login"
  if (pathname === "/account") return null
  return role === "MANAGER" ? null : "/"
}
