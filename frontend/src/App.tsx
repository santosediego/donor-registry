import { Route, Routes } from 'react-router'
import { HomePage } from './pages/HomePage'
import { NotFoundPage } from './pages/NotFoundPage'
import { SetupPage } from './pages/SetupPage'
import { SetupCodeProvider } from './setup/SetupCodeContext'

export function App() {
  return (
    <SetupCodeProvider>
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/setup" element={<SetupPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </SetupCodeProvider>
  )
}
