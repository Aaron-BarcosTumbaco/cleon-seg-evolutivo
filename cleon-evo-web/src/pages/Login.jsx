import { useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import '../styles/Login.scss'

export default function Login() {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const { user, loading, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()

  if (loading) return <div className="min-vh-100 d-flex align-items-center justify-content-center"><div className="spinner-border text-primary" /></div>
  if (user) return <Navigate to="/" replace />

  async function handleSubmit(event) {
    event.preventDefault()
    setError('')
    setSubmitting(true)
    try {
      await login(username.trim(), password)
      const destination = location.state?.from
      navigate(destination ? `${destination.pathname}${destination.search || ''}` : '/', { replace: true })
    } catch (err) {
      const status = err.response?.status
      setError(status === 401 || status === 403
        ? 'Usuario o contraseña incorrectos.'
        : 'No se pudo iniciar sesión. Verifica que los backends estén disponibles.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="login-page d-flex align-items-center justify-content-center p-3">
      <div className="card login-card border-0 shadow-lg w-100">
        <div className="card-body p-4 p-md-5">
          <div className="text-center mb-4">
            <div className="login-logo mx-auto mb-3"><i className="bi bi-heart-pulse" /></div>
            <h1 className="h3 fw-bold mb-1">Seguimiento Evolutivo</h1>
            <p className="text-secondary mb-0">Acceso al sistema clínico</p>
          </div>

          {error && <div className="alert alert-danger" role="alert">{error}</div>}

          <form onSubmit={handleSubmit}>
            <div className="mb-3">
              <label htmlFor="username" className="form-label fw-semibold">Usuario</label>
              <div className="input-group">
                <span className="input-group-text"><i className="bi bi-person" /></span>
                <input id="username" className="form-control" autoComplete="username"
                  value={username} onChange={(e) => setUsername(e.target.value)}
                  placeholder="Ingresa tu usuario" required disabled={submitting} />
              </div>
            </div>
            <div className="mb-4">
              <label htmlFor="password" className="form-label fw-semibold">Contraseña</label>
              <div className="input-group">
                <span className="input-group-text"><i className="bi bi-lock" /></span>
                <input id="password" className="form-control" type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password" value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Ingresa tu contraseña" required disabled={submitting} />
                <button className="btn btn-outline-secondary" type="button"
                  aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                  onClick={() => setShowPassword((value) => !value)}>
                  <i className={`bi ${showPassword ? 'bi-eye-slash' : 'bi-eye'}`} />
                </button>
              </div>
            </div>
            <button className="btn btn-primary w-100 py-2 fw-semibold" type="submit" disabled={submitting}>
              {submitting ? <><span className="spinner-border spinner-border-sm me-2" />Ingresando...</> :
                <><i className="bi bi-box-arrow-in-right me-2" />Iniciar sesión</>}
            </button>
          </form>
          <p className="text-center text-secondary small mt-4 mb-0">Acceso exclusivo para personal autorizado</p>
        </div>
      </div>
    </main>
  )
}
