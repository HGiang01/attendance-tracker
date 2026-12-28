export function devApiBaseUrl(baseUrl: string) {
  if (!/^https?:\/\/(localhost|127\.0\.0\.1)(:|\/|$)/i.test(baseUrl)) {
    return baseUrl
  }

  // On a phone, localhost points to the phone itself, so use the Vite proxy.
  return new URL(baseUrl).pathname
}
