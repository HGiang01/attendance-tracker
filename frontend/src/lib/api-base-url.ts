export function devApiBaseUrl(baseUrl: string, hostname: string) {
  if (!/^https?:\/\/(localhost|127\.0\.0\.1)(:|\/|$)/i.test(baseUrl)) {
    return baseUrl
  }

  // On a phone, localhost points to the phone itself.
  const url = new URL(baseUrl)
  url.hostname = hostname
  return url.href
}
