
const clinicalItems = [
    { title: 'Historia Clínica', count: 1, icon: 'bi-file-earmark-medical', color: 'blue' },
    { title: 'Anamnesis', count: 3, icon: 'bi-clipboard2-pulse', color: 'purple' },
    { title: 'Exámenes Físicos', count: 2, icon: 'bi-activity', color: 'teal' },
    { title: 'Hospitalizaciones', count: 1, icon: 'bi-hospital', color: 'orange' }
]

function ClinicalCards() {
    return (
        <section className="clinical-grid">
            {clinicalItems.map((item) => (
                <article className="clinical-card card" key={item.title}>
                    <div className={`clinical-icon ${item.color}`}>
                        <i className={`bi ${item.icon}`}></i>
                    </div>

                    <div className="clinical-info">
                        <h2>{item.title}</h2>
                        <span className="clinical-count">{item.count}</span>
                        <div className="clinical-details">
                            Ver detalles <i className="bi bi-chevron-right"></i>
                        </div>
                    </div>
                </article>
            ))}
        </section>
    )
}

export default ClinicalCards
