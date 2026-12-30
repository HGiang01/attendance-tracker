import { FormsPage } from "@/pages/manager/forms-page"
import { RequestPage } from "@/pages/request-page"
import { SentRequestsPage } from "@/pages/sent-requests-page"
import {
  BrowserRouter,
  Navigate,
  Outlet,
  Route,
  Routes,
  useLocation,
} from "react-router"
import { LoaderCircle } from "lucide-react"
import { logout, useCurrentUser, useUserStore } from "@/features/auth"
import { AccountConsent } from "@/features/consent"
import { useRequestNotifications } from "@/features/notification"
import { ManagerAttendancePage } from "@/pages/manager/manager-attendance-page"
import { ManagerPortalPage } from "@/pages/manager/manager-portal-page"
import { RequestInboxPage } from "@/pages/manager/request-inbox-page"
import { RequestDetailPage } from "@/pages/manager/request-detail-page"
import { ProjectListPage } from "@/pages/manager/project-list-page"
import { ProjectFormPage } from "@/pages/manager/project-form-page"
import {
  AuditLog,
  MonthDeletion,
  PositionList,
  SettingsForm,
  StorageUsage,
  UserList,
} from "@/features/admin"
import { AdminPortalPage } from "@/pages/admin/admin-portal-page"
import { AdminToolPage } from "@/pages/admin/admin-tool-page"
import { portalRedirect } from "./portal-redirect"
import { IntroductionPage } from "@/pages/introduction-page"
import { SignupPage } from "@/pages/signup-page"
import { LoginPage } from "@/pages/login-page"
import { ForgotPasswordPage } from "@/pages/forgot-password-page"
import { GuidePage } from "@/pages/guide-page"
import { HelpPage } from "@/pages/help-page"
import { PrivacyPage } from "@/pages/privacy-page"
import { AttendancePage } from "@/pages/attendance-page"
import { AccountPage } from "@/pages/account-page"

function PortalLayout() {
  const { pathname } = useLocation()
  const { user, checking } = useCurrentUser()
  useRequestNotifications(user?.id)

  if (checking) {
    return (
      <div className="grid min-h-dvh place-items-center" role="status">
        <LoaderCircle className="animate-spin text-muted-foreground" />
      </div>
    )
  }

  const redirect = portalRedirect(
    pathname,
    user?.role,
    user?.isAttendanceRequired
  )
  const page =
    pathname === "/" && user?.isAttendanceRequired ? (
      <AttendancePage />
    ) : redirect ? (
      <Navigate to={redirect} replace />
    ) : (
      <Outlet />
    )
  if (!user) return page
  return (
    <AccountConsent userId={user.id} onLogout={logout}>
      {page}
    </AccountConsent>
  )
}

const adminTools = [
  ["users", UsersPanel],
  ["positions", PositionList],
  ["settings", SettingsForm],
  ["storage", StorageUsage],
  ["deletion", MonthDeletion],
  ["audit", AuditLog],
] as const

function UsersPanel() {
  const adminId = useUserStore((state) => state.user?.id ?? "")
  return <UserList adminId={adminId} />
}

export function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<PortalLayout />}>
          <Route path="/" element={<IntroductionPage />} />
          <Route path="/requests" element={<SentRequestsPage />} />
          <Route path="/requests/new" element={<RequestPage />} />
          <Route path="/account" element={<AccountPage />} />
          <Route path="/attendance" element={<Navigate to="/" replace />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/signup" element={<SignupPage />} />
          <Route path="/manager" element={<ManagerPortalPage />} />
          <Route
            path="/manager/attendance"
            element={<ManagerAttendancePage />}
          />
          <Route path="/manager/requests" element={<RequestInboxPage />} />
          <Route path="/manager/requests/:id" element={<RequestDetailPage />} />
          <Route path="/manager/forms" element={<FormsPage />} />
          <Route path="/manager/projects" element={<ProjectListPage />} />
          <Route
            path="/manager/projects/:id/edit"
            element={<ProjectFormPage />}
          />
          <Route path="/manager/projects/new" element={<ProjectFormPage />} />
          <Route path="/admin" element={<AdminPortalPage />} />
          {adminTools.map(([tool, Panel]) => (
            <Route
              key={tool}
              path={"/admin/" + tool}
              element={
                <AdminToolPage tool={tool}>
                  <Panel />
                </AdminToolPage>
              }
            />
          ))}
        </Route>
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/guide" element={<GuidePage />} />
        <Route path="/help" element={<HelpPage />} />
        <Route path="/privacy" element={<PrivacyPage />} />
      </Routes>
    </BrowserRouter>
  )
}
