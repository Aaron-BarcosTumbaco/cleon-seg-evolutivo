
function Patient() {
    return (
        <section className="patient-header card">
            <div className="patient-avatar">
                <i className="bi bi-person-fill"></i>
            </div>

            <div className="patient-info">
                <h1>María López García</h1>

                <div className="patient-details">
                    <span>Cédula: 0934567890</span>
                    <span>Edad: 42 años</span>
                    <span>HC: HC-000123</span>
                </div>
            </div>
        </section>
    )
}

export default Patient
