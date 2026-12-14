import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'

export default function Navbar() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function handleLogout() {
    setBusy(true)
    setError('')
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch {
      setError('No se pudo confirmar el cierre de sesión. Inténtalo de nuevo.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <nav className="navbar px-4 d-flex justify-content-between gap-2">
      <span className="navbar-brand mb-0">Seguimiento Evolutivo</span>
      <div className="d-flex align-items-center gap-3">
        <span className="text-secondary small d-none d-sm-inline">
          <i className="bi bi-person-circle me-1" />{user?.username}
        </span>
        <button type="button" className="btn btn-outline-danger btn-sm" disabled={busy} onClick={handleLogout}>
          <i className="bi bi-box-arrow-right me-1" />Salir
        </button>
      </div>
      {error && <div className="alert alert-warning w-100 mb-0 py-1" role="alert">{error}</div>}
    </nav>
  )
}
