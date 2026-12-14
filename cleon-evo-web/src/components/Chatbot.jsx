import { useEffect, useRef, useState } from "react";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import axiosClient from "../api/axiosClient";
import "../styles/Chatbot.scss";

const API = "/v1/seguimiento-evolutivo/chatbot";

const sugerencias = [
    {
        titulo: "Resumen clínico",
        icono: "bi-file-earmark-medical",
        pregunta: "Realiza un resumen de los hallazgos clínicos relevantes del paciente."
    },
    {
        titulo: "Evolución clínica",
        icono: "bi-graph-up-arrow",
        pregunta: "¿Qué cambios se observan en la evolución clínica del paciente?"
    },
    {
        titulo: "Signos vitales",
        icono: "bi-activity",
        pregunta: "Analiza los signos vitales registrados del paciente."
    },
    {
        titulo: "Antecedentes y alergias",
        icono: "bi-shield-check",
        pregunta: "¿Qué antecedentes personales, familiares y alergias presenta el paciente?"
    }
];

export default function Chatbot({ cedula }) {
    const [contextoId, setContextoId] = useState("");
    const [pregunta, setPregunta] = useState("");
    const [mensajes, setMensajes] = useState([]);
    const [inicializando, setInicializando] = useState(Boolean(cedula));
    const [consultando, setConsultando] = useState(false);
    const [error, setError] = useState("");
    const [intento, setIntento] = useState(0);

    const contenedorRef = useRef(null);
    const solicitudRef = useRef(null);

    useEffect(() => {
        if (!cedula) return;

        const controller = new AbortController();

        async function crearContexto() {
            setInicializando(true);
            setContextoId("");
            setError("");

            try {
                const { data } = await axiosClient.post(
                    `${API}/contexto/${encodeURIComponent(cedula)}`,
                    null,
                    { signal: controller.signal }
                );

                if (controller.signal.aborted) return;

                if (!data.contextoId) {
                    throw new Error("Contexto no disponible");
                }

                setContextoId(data.contextoId);
            } catch (err) {
                if (controller.signal.aborted) return;

                setError(obtenerError(err));
            } finally {
                if (!controller.signal.aborted) {
                    setInicializando(false);
                }
            }
        }

        crearContexto();

        return () => controller.abort();
    }, [cedula, intento]);

    useEffect(() => {
        const contenedor = contenedorRef.current;

        if (contenedor) {
            contenedor.scrollTop = contenedor.scrollHeight;
        }
    }, [mensajes, consultando, error]);

    useEffect(() => {
        return () => solicitudRef.current?.abort();
    }, []);

    function obtenerError(err) {
        const status = err.response?.status;

        if (status === 401) {
            return "Tu sesión ha expirado. Inicia sesión nuevamente.";
        }

        if (status === 403) {
            return "No tienes permisos para realizar esta consulta.";
        }

        if (status === 404 || status === 410) {
            return "El contexto del paciente no está disponible. Vuelve a vincularlo.";
        }

        if (status === 422) {
            return "No se pudo procesar la consulta con el contexto clínico disponible.";
        }

        if (status >= 500) {
            return "No se pudo generar la respuesta. Verifica que el backend y Ollama estén funcionando.";
        }

        return "No se pudo completar la solicitud. Inténtalo nuevamente.";
    }

    async function enviarPregunta(texto) {
        const consulta = texto.trim();

        if (!consulta || consulta.length > 1000 || !contextoId
            || inicializando || solicitudRef.current) return;

        const controller = new AbortController();
        solicitudRef.current = controller;

        setError("");
        setPregunta("");
        setConsultando(true);

        setMensajes((anteriores) => [
            ...anteriores,
            {
                id: crypto.randomUUID(),
                rol: "usuario",
                contenido: consulta
            }
        ]);

        try {
            const { data } = await axiosClient.post(
                `${API}/consultar`,
                {
                    contextoId,
                    pregunta: consulta
                },
                { signal: controller.signal }
            );

            if (controller.signal.aborted) return;

            if (typeof data.respuesta !== "string" || !data.respuesta.trim()) {
                throw new Error("Respuesta vacía");
            }

            setMensajes((anteriores) => [
                ...anteriores,
                {
                    id: crypto.randomUUID(),
                    rol: "asistente",
                    contenido: data.respuesta,
                    fuentesClinicas: data.fuentesClinicas || [],
                    fuentesConocimiento: data.fuentesConocimiento || []
                }
            ]);
        } catch (err) {
            if (controller.signal.aborted) return;

            setError(obtenerError(err));
            setPregunta(consulta);

            if ([404, 410].includes(err.response?.status)) {
                setContextoId("");
            }
        } finally {
            if (solicitudRef.current === controller) {
                solicitudRef.current = null;
                setConsultando(false);
            }
        }
    }

    function reiniciarChat() {
        solicitudRef.current?.abort();
        solicitudRef.current = null;

        setMensajes([]);
        setPregunta("");
        setError("");
        setConsultando(false);
    }

    function vincularPaciente() {
        setInicializando(true);
        setIntento((anterior) => anterior + 1);
    }

    function manejarEnvio(e) {
        e.preventDefault();
        enviarPregunta(pregunta);
    }

    function manejarTeclado(e) {
        if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
            e.preventDefault();
            enviarPregunta(pregunta);
        }
    }

    const disponible = Boolean(contextoId) && !inicializando;

    return (
        <section className="chatbot">
            <header className="chatbot-encabezado">
                <div className="chatbot-icono">
                    <i className="bi bi-robot" />
                </div>

                <div className="chatbot-titulo">
                    <h3>Asistente clínico</h3>

                    <span className={disponible ? "chatbot-estado activo" : "chatbot-estado"}>
                        <i className="bi bi-circle-fill" />
                        {!cedula
                            ? "Sin paciente seleccionado"
                            : inicializando
                                ? "Vinculando paciente..."
                                : disponible
                                    ? "Paciente vinculado"
                                    : "Contexto no disponible"}
                    </span>
                </div>

                <button
                    type="button"
                    className="chatbot-reiniciar"
                    title="Limpiar conversación"
                    aria-label="Limpiar conversación"
                    disabled={!mensajes.length || consultando}
                    onClick={reiniciarChat}
                >
                    <i className="bi bi-arrow-clockwise" />
                </button>
            </header>

            <div
                className="chatbot-conversacion"
                ref={contenedorRef}
                role="log"
                aria-live="polite"
            >
                {!cedula ? (
                    <div className="chatbot-bienvenida">
                        <div className="chatbot-bienvenida-icono">
                            <i className="bi bi-robot" />
                        </div>

                        <h4>Asistente de seguimiento evolutivo</h4>
                        <p>Selecciona un paciente para comenzar una consulta clínica.</p>
                    </div>
                ) : inicializando ? (
                    <div className="chatbot-bienvenida">
                        <div className="spinner-border text-primary" role="status">
                            <span className="visually-hidden">Cargando</span>
                        </div>

                        <h4>Preparando contexto clínico</h4>
                        <p>Vinculando los registros del paciente con el asistente.</p>
                    </div>
                ) : disponible && mensajes.length === 0 ? (
                    <div className="chatbot-bienvenida">
                        <div className="chatbot-bienvenida-icono">
                            <i className="bi bi-robot" />
                        </div>

                        <h4>¿Qué desea consultar?</h4>
                        <p>Realice una pregunta sobre los registros clínicos del paciente.</p>

                        <div className="chatbot-sugerencias">
                            {sugerencias.map((item) => (
                                <button
                                    type="button"
                                    key={item.titulo}
                                    onClick={() => enviarPregunta(item.pregunta)}
                                    disabled={consultando}
                                >
                                    <i className={`bi ${item.icono}`} />
                                    <span>{item.titulo}</span>
                                </button>
                            ))}
                        </div>
                    </div>
                ) : null}

                {mensajes.map((mensaje) => (
                    <div
                        className={`chatbot-mensaje ${mensaje.rol}`}
                        key={mensaje.id}
                    >
                        {mensaje.rol === "asistente" && (
                            <div className="chatbot-mensaje-avatar">
                                <i className="bi bi-robot" />
                            </div>
                        )}

                        <div className="chatbot-burbuja">
                            {mensaje.rol === "usuario" ? (
                                <p>{mensaje.contenido}</p>
                            ) : (
                                <>
                                    <ReactMarkdown
                                        remarkPlugins={[remarkGfm]}
                                        disallowedElements={["img", "a"]}
                                        unwrapDisallowed
                                    >
                                        {mensaje.contenido}
                                    </ReactMarkdown>

                                    {mensaje.fuentesClinicas.length > 0 && (
                                        <details className="chatbot-fuentes">
                                            <summary>
                                                <i className="bi bi-file-earmark-text" />
                                                Fuentes clínicas ({mensaje.fuentesClinicas.length})
                                            </summary>

                                            <ul>
                                                {mensaje.fuentesClinicas.map((fuente, i) => (
                                                    <li key={i}>{fuente}</li>
                                                ))}
                                            </ul>
                                        </details>
                                    )}

                                    {mensaje.fuentesConocimiento.length > 0 && (
                                        <details className="chatbot-fuentes">
                                            <summary>
                                                <i className="bi bi-book" />
                                                Base de conocimiento ({mensaje.fuentesConocimiento.length})
                                            </summary>

                                            <ul>
                                                {mensaje.fuentesConocimiento.map((fuente, i) => (
                                                    <li key={fuente.id || i}>
                                                        <strong>{fuente.tema}</strong>
                                                        <span>{fuente.contenido}</span>
                                                    </li>
                                                ))}
                                            </ul>
                                        </details>
                                    )}
                                </>
                            )}
                        </div>
                    </div>
                ))}

                {consultando && (
                    <div className="chatbot-mensaje asistente">
                        <div className="chatbot-mensaje-avatar">
                            <i className="bi bi-robot" />
                        </div>

                        <div className="chatbot-burbuja chatbot-procesando">
                            <div className="chatbot-puntos">
                                <span />
                                <span />
                                <span />
                            </div>

                            <span>Analizando registros clínicos...</span>
                        </div>
                    </div>
                )}

                {error && (
                    <div className="chatbot-error" role="alert">
                        <i className="bi bi-exclamation-circle" />
                        <span>{error}</span>
                    </div>
                )}

                {cedula && !disponible && !inicializando && (
                    <button
                        type="button"
                        className="chatbot-reintentar"
                        onClick={vincularPaciente}
                    >
                        <i className="bi bi-arrow-clockwise" />
                        Volver a vincular paciente
                    </button>
                )}
            </div>

            <footer className="chatbot-pie">
                <form className="chatbot-formulario" onSubmit={manejarEnvio}>
                    <textarea
                        rows={2}
                        maxLength={1000}
                        aria-label="Consulta clínica"
                        placeholder={disponible
                            ? "Escribe tu consulta clínica..."
                            : "Selecciona y vincula un paciente..."}
                        value={pregunta}
                        disabled={!disponible || consultando}
                        onChange={(e) => setPregunta(e.target.value)}
                        onKeyDown={manejarTeclado}
                    />

                    <button
                        type="submit"
                        title="Enviar consulta"
                        aria-label="Enviar consulta"
                        disabled={!disponible || consultando || !pregunta.trim()}
                    >
                        <i className="bi bi-send-fill" />
                    </button>
                </form>

                <div className="chatbot-nota">
                    <span>Verifique las respuestas con los registros clínicos.</span>
                    <span>{pregunta.length}/1000</span>
                </div>
            </footer>
        </section>
    );
}