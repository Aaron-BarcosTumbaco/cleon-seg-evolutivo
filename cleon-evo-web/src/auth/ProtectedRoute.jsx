import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './AuthContext'

export default function ProtectedRoute() {
  const { user, loading } = useAuth()
  const location = useLocation()

  if (loading) {
    return (
      <div className="min-vh-100 d-flex align-items-center justify-content-center" role="status">
        <div className="spinner-border text-primary" aria-label="Verificando sesión" />
      </div>
    )
  }

  return user ? <Outlet /> : <Navigate to="/login" replace state={{ from: location }} />
}
