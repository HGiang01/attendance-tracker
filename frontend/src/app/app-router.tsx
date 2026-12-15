import { BrowserRouter, Route, Routes } from "react-router"
import { IntroductionPage } from "@/pages/introduction-page"
import { SignupPage } from "@/pages/signup-page"
import { LoginPage } from "@/pages/login-page"

export function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<IntroductionPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signup" element={<SignupPage />} />
      </Routes>
    </BrowserRouter>
  )
}
