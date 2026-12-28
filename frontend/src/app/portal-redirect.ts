export function portalRedirect(
  pathname: string,
  role?: string,
  isAttendanceRequired = false
) {
  if (/^\/(login|signup)\/*$/i.test(pathname)) {
    if (!role) return null
    return role === "MANAGER" && !isAttendanceRequired ? "/manager" : "/"
  }
  if (pathname === "/") {
    if (!role || isAttendanceRequired) return null
    return role === "MANAGER" ? "/manager" : "/account"
  }
  if (!role) return "/login"
  if (/^\/requests(\/new)?\/*$/i.test(pathname)) return null
  if (/^\/(account|attendance)\/*$/i.test(pathname)) return null
  return role === "MANAGER" ? null : "/"
}
