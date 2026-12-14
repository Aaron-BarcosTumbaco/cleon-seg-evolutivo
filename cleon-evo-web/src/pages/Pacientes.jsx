import { useState } from "react";
import axiosClient from "../api/axiosClient";
import Chatbot from "../components/Chatbot";
import "../styles/Pacientes.scss";

export default function Pacientes() {
    const [cedula, setCedula] = useState("");
    const [historial, setHistorial] = useState(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    async function buscarPaciente(e) {
        e.preventDefault();

        if (loading) return;

        setError("");

        if (!/^\d{10}$/.test(cedula)) {
            setError("Ingresa una cédula de 10 dígitos.");
            return;
        }

        setHistorial(null);
        setLoading(true);

        try {
            const { data } = await axiosClient.get(
                `/v1/seguimiento-evolutivo/paciente/cedula/${encodeURIComponent(cedula)}`
            );

            setHistorial(data);
        } catch (err) {
            const status = err.response?.status;

            if (status === 404) {
                setError("No se encontró la información clínica del paciente.");
            } else if (status === 401) {
                setError("Tu sesión ha expirado. Inicia sesión nuevamente.");
            } else if (status === 403) {
                setError("No tienes permisos para consultar esta información.");
            } else if (status >= 500) {
                setError("Ocurrió un error al consultar el historial clínico.");
            } else {
                setError("No se pudo conectar con el servicio de historial clínico.");
            }
        } finally {
            setLoading(false);
        }
    }

    function contarRegistros(registros) {
        if (Array.isArray(registros)) return registros.length;

        return registros && typeof registros === "object"
            && Object.keys(registros).length > 0 ? 1 : 0;
    }

    const historia = Array.isArray(historial?.historiaClinica)
        ? historial.historiaClinica[0]
        : historial?.historiaClinica;

    const nombrePaciente = historia?.nombrePaciente
        || historial?.anamnesis?.[0]?.nombrePaciente
        || historial?.examenesFisicos?.[0]?.nombrePaciente
        || "Nombre no disponible";

    const tarjetas = [
        {
            titulo: "Historia Clínica",
            cantidad: contarRegistros(historial?.historiaClinica),
            icono: "bi-file-earmark-medical"
        },
        {
            titulo: "Hospitalizaciones",
            cantidad: contarRegistros(historial?.hospitalizaciones),
            icono: "bi-hospital"
        },
        {
            titulo: "Anamnesis",
            cantidad: contarRegistros(historial?.anamnesis),
            icono: "bi-clipboard2-pulse"
        },
        {
            titulo: "Exámenes Físicos",
            cantidad: contarRegistros(historial?.examenesFisicos),
            icono: "bi-activity"
        }
    ];

    return (
        <section className="pacientes">
            <div className="pacientes-encabezado">
                <h2>Pacientes</h2>
                <p>Consulta el historial clínico y analiza la evolución del paciente.</p>
            </div>

            <form className="pacientes-buscador" onSubmit={buscarPaciente}>
                <label htmlFor="cedulaPaciente">Cédula del paciente</label>

                <div className="pacientes-busqueda">
                    <input
                        id="cedulaPaciente"
                        type="text"
                        inputMode="numeric"
                        maxLength={10}
                        placeholder="Ingrese la cédula"
                        value={cedula}
                        disabled={loading}
                        onChange={(e) => setCedula(e.target.value.replace(/\D/g, ""))}
                    />

                    <button type="submit" disabled={loading}>
                        <i className={`bi ${loading ? "bi-hourglass-split" : "bi-search"}`} />
                        {loading ? " Buscando..." : " Buscar"}
                    </button>
                </div>
            </form>

            {error && (
                <div className="alert alert-warning mt-3" role="alert">
                    {error}
                </div>
            )}

            <div className="pacientes-resultados">
                <div className="pacientes-panel">
                    {historial ? (
                        <>
                            <div className="pacientes-informacion">
                                <div className="pacientes-avatar">
                                    <i className="bi bi-person" />
                                </div>

                                <div>
                                    <span>Paciente encontrado</span>
                                    <h3>{nombrePaciente}</h3>
                                    <p>Cédula: {historial.cedula}</p>
                                </div>
                            </div>

                            <h3 className="pacientes-subtitulo">
                                Resumen del historial clínico
                            </h3>

                            <div className="clinical-cards">
                                {tarjetas.map((card) => (
                                    <article className="clinical-card" key={card.titulo}>
                                        <div className="clinical-card-icono">
                                            <i className={`bi ${card.icono}`} />
                                        </div>

                                        <h3>{card.cantidad}</h3>
                                        <p>{card.titulo}</p>
                                    </article>
                                ))}
                            </div>

                            <div className="pacientes-fuente">
                                <i className="bi bi-database" />

                                <div>
                                    <h4>Registros clínicos</h4>
                                    <p>Información recuperada de SGHospitalización.</p>
                                </div>
                            </div>
                        </>
                    ) : (
                        <div className="pacientes-vacio">
                            <div className="pacientes-avatar">
                                <i className={`bi ${loading ? "bi-hourglass-split" : "bi-person-search"}`} />
                            </div>

                            <h3>{loading ? "Buscando paciente" : "Selecciona un paciente"}</h3>

                            <p>
                                {loading
                                    ? "Recuperando los registros clínicos..."
                                    : "Ingresa la cédula del paciente para consultar su información clínica."}
                            </p>
                        </div>
                    )}
                </div>

                <Chatbot
                    key={historial?.cedula || "sin-paciente"}
                    cedula={historial?.cedula}
                />
            </div>
        </section>
    );
}