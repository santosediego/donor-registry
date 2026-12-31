import { Route, Routes } from 'react-router'
import { LoginPage } from './pages/LoginPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { RecoveryPage } from './pages/RecoveryPage'
import { SignedInRoute } from './pages/SignedInRoute'
import { DonorList } from './features/donors/DonorList'
import { SetupPage } from './features/setup/SetupPage'
import { SetupCodeProvider } from './features/setup/SetupCodeContext'

export function App() {
  return (
    <SetupCodeProvider>
      <Routes>
        {/* Every screen behind the login goes inside this route, and gets the bar from it */}
        <Route element={<SignedInRoute />}>
          <Route path="/" element={<DonorList />} />
        </Route>
        <Route path="/setup" element={<SetupPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/recuperar-senha" element={<RecoveryPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </SetupCodeProvider>
  )
}
