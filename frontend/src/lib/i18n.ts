import i18n from "i18next"
import LanguageDetector from "i18next-browser-languagedetector"
import { initReactI18next } from "react-i18next"
import viCommon from "@/locales/vi/common.json"
import viHelp from "@/locales/vi/help.json"
import viAuth from "@/locales/vi/auth.json"
import viIntroduction from "@/locales/vi/introduction.json"
import viAttendance from "@/locales/vi/attendance.json"
import viEmployee from "@/locales/vi/employee.json"
import viConsent from "@/locales/vi/consent.json"
import viAdmin from "@/locales/vi/admin.json"
import viGuide from "@/locales/vi/guide.json"
import enCommon from "@/locales/en/common.json"
import enHelp from "@/locales/en/help.json"
import enAuth from "@/locales/en/auth.json"
import enIntroduction from "@/locales/en/introduction.json"
import enAttendance from "@/locales/en/attendance.json"
import enEmployee from "@/locales/en/employee.json"
import enConsent from "@/locales/en/consent.json"
import enAdmin from "@/locales/en/admin.json"
import enGuide from "@/locales/en/guide.json"

const vi = {
  common: viCommon,
  help: viHelp,
  auth: viAuth,
  introduction: viIntroduction,
  attendance: viAttendance,
  employee: viEmployee,
  consent: viConsent,
  admin: viAdmin,
  guide: viGuide,
}

const en = {
  common: enCommon,
  help: enHelp,
  auth: enAuth,
  introduction: enIntroduction,
  attendance: enAttendance,
  employee: enEmployee,
  consent: enConsent,
  admin: enAdmin,
  guide: enGuide,
} satisfies typeof vi

export const resources = { vi, en }

i18n.on("languageChanged", (language) => {
  document.documentElement.lang = language
})

void i18n
  .use(LanguageDetector)
  .use(initReactI18next)
  .init({
    resources,
    ns: Object.keys(vi),
    defaultNS: "common",
    supportedLngs: Object.keys(resources),
    fallbackLng: "vi",
    detection: { order: ["localStorage"], caches: ["localStorage"] },
    interpolation: { escapeValue: false },
  })
