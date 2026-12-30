export function portalRedirect(
  pathname: string,
  role?: string,
  isAttendanceRequired = false
) {
  if (/^\/(login|signup)\/*$/i.test(pathname)) {
    if (!role) return null
    if (role === "ADMIN") return "/admin"
    return role === "MANAGER" && !isAttendanceRequired ? "/manager" : "/"
  }
  if (pathname === "/") {
    if (role === "ADMIN") return "/admin"
    if (!role || isAttendanceRequired) return null
    return role === "MANAGER" ? "/manager" : "/account"
  }
  if (!role) return "/login"
  if (/^\/requests(\/new)?\/*$/i.test(pathname)) return null
  if (/^\/(account|attendance)\/*$/i.test(pathname)) return null
  const portalRole = /^\/admin(\/|$)/i.test(pathname) ? "ADMIN" : "MANAGER"
  return role === portalRole ? null : "/"
}
