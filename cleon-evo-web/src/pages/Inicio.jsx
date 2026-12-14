import { useEffect, useState } from 'react'
import axiosClient from '../api/axiosClient'
import { useAuth } from '../auth/AuthContext'
import '../styles/Inicio.scss'

export default function Inicio() {
    const { user } = useAuth()
    const [medico, setMedico] = useState(null)
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')

    async function cargarPerfil(signal) {
        setLoading(true)
        setError('')

        try {
        const { data } = await axiosClient.get('/v1/medico/me', { signal })
        setMedico(data)
        } catch (err) {
        if (err.code === 'ERR_CANCELED') return
        setError('No se pudo cargar la información del médico.')
        } finally {
        if (!signal?.aborted) setLoading(false)
        }
    }

    useEffect(() => {
        const controller = new AbortController()
        cargarPerfil(controller.signal)
        return () => controller.abort()
    }, [])

    return (
        <section className="inicio">
        <div className="inicio-encabezado">
            <h2>Inicio</h2>
            <p>Bienvenido al sistema de Seguimiento Evolutivo.</p>
        </div>

        {loading && <div className="alert alert-info">Cargando perfil médico...</div>}

        {error && (
            <div className="alert alert-warning d-flex justify-content-between align-items-center gap-2">
            <span>{error}</span>
            <button className="btn btn-outline-secondary btn-sm" onClick={() => cargarPerfil()}>
                Reintentar
            </button>
            </div>
        )}

        {!loading && (
            <div className="inicio-grid">
            <article className="inicio-card inicio-perfil">
                <div className="inicio-perfil-principal">
                    <div className="inicio-card-icono inicio-perfil-icono">
                    <i className="bi bi-person-vcard" />
                    </div>

                    <div className="inicio-perfil-nombre">
                    <span className="inicio-etiqueta">Perfil médico</span>
                    <h3>{medico?.nombreCompleto || 'Nombre no disponible'}</h3>
                    </div>
                </div>

                <div className="inicio-perfil-detalles">
                    <div className="inicio-perfil-dato">
                    <i className="bi bi-person-badge" />
                    <div>
                        <span>Cédula</span>
                        <strong>{medico?.cedula || 'No registrada'}</strong>
                    </div>
                    </div>

                    <div className="inicio-perfil-dato">
                    <i className="bi bi-heart-pulse" />
                    <div>
                        <span>Especialidad</span>
                        <strong>{medico?.especialidad || 'No registrada'}</strong>
                    </div>
                    </div>
                </div>
                </article>

            <article className="inicio-card">
                <div className="inicio-card-icono">
                <i className="bi bi-search" />
                </div>
                <h3>Buscar paciente</h3>
                <p>Consulta la información clínica de un paciente mediante su cédula.</p>
                <span className="inicio-nota">Disponible desde el módulo de pacientes</span>
            </article>

            <article className="inicio-card">
                <div className="inicio-card-icono">
                <i className="bi bi-clipboard2-pulse" />
                </div>
                <h3>Seguimiento evolutivo</h3>
                <p>Registra y consulta la evolución clínica de los pacientes.</p>
                <span className="inicio-nota">Selecciona primero un paciente</span>
            </article>
            </div>
        )}
        </section>
    )
}