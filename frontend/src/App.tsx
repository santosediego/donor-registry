import { Route, Routes } from 'react-router'
import { HomePage } from './pages/HomePage'
import { LoginPage } from './pages/LoginPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { RecoveryPage } from './pages/RecoveryPage'
import { SetupPage } from './features/setup/SetupPage'
import { SetupCodeProvider } from './features/setup/SetupCodeContext'

export function App() {
  return (
    <SetupCodeProvider>
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/setup" element={<SetupPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/recuperar-senha" element={<RecoveryPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </SetupCodeProvider>
  )
}
