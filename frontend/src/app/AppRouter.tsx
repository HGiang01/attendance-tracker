import { BrowserRouter, Route, Routes } from "react-router"
import { IntroductionPage } from "@/pages/IntroductionPage"
import { SignupPage } from "@/pages/SignupPage"

export function AppRouter() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<IntroductionPage />} />
        <Route path="/signup" element={<SignupPage />} />
      </Routes>
    </BrowserRouter>
  )
}
