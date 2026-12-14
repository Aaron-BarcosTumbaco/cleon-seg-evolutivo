import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import axiosClient from '../api/axiosClient'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)

  const refreshSession = useCallback(async () => {
    try {
      const { data } = await axiosClient.get('/auth/me')
      setUser({ username: data.username })
    } catch {
      setUser(null)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { void refreshSession() }, [refreshSession])

  async function login(username, password) {
    await axiosClient.post('/auth/login', { username, password })
    // The cookie is HttpOnly; verify the session through the backend.
    const { data } = await axiosClient.get('/auth/me')
    setUser({ username: data.username })
  }

  async function logout() {
    try {
      await axiosClient.post('/auth/logout')
    } finally {
      setUser(null)
    }
  }

  return (
    <AuthContext.Provider value={{ user, loading, login, logout, refreshSession }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth debe usarse dentro de AuthProvider')
  return context
}
