import { useState } from "react";
import { NavLink } from "react-router-dom";

function Sidebar() {
    const [collapsed, setCollapsed] = useState(false);

    const menuItems = [
        { label: "Inicio", icon: "bi-house-door", href: "/" },
        { label: "Pacientes", icon: "bi-person-vcard", href: "/pacientes" },
        { label: "Hospitalizaciones", icon: "bi-hospital", href: null },
        { label: "Historia Clínica", icon: "bi-file-earmark-medical", href: null },
        { label: "Anamnesis", icon: "bi-clipboard2-pulse", href: null },
        { label: "Exámenes Físicos", icon: "bi-activity", href: null },
        { label: "Reportes", icon: "bi-graph-up", href: null },
        { label: "Configuración", icon: "bi-gear", href: null }
    ];

    return (
        <aside className={`sidebar ${collapsed ? "collapsed" : ""}`}>
            <div className="sidebar-brand">
                <i className="bi bi-heart-pulse brand-icon"></i>
                {!collapsed && <span>Seguimiento Evolutivo del Paciente</span>}
            </div>

            <div className="sidebar-menu-header">
                <button
                    type="button"
                    className="sidebar-toggle"
                    onClick={() => setCollapsed(!collapsed)}
                    title={collapsed ? "Expandir menú" : "Contraer menú"}
                    aria-label={collapsed ? "Expandir menú" : "Contraer menú"}
                >
                    <i className={`bi ${collapsed ? "bi-list" : "bi-chevron-left"}`}></i>
                </button>
            </div>

            <ul className="nav nav-pills flex-column gap-2">
                {menuItems.map((item) => (
                    <li className="nav-item" key={item.label}>
                        {item.href ? (
                            <NavLink
                                to={item.href}
                                end={item.href === "/"}
                                className={({ isActive }) => `nav-link ${isActive ? "active" : ""}`}
                                title={collapsed ? item.label : undefined}
                            >
                                <i className={`bi ${item.icon}`}></i>
                                {!collapsed && <span>{item.label}</span>}
                            </NavLink>
                        ) : (
                            <span
                                className="nav-link sidebar-disabled"
                                title={collapsed ? item.label : "Próximamente"}
                                aria-disabled="true"
                            >
                                <i className={`bi ${item.icon}`}></i>
                                {!collapsed && <span>{item.label}</span>}
                            </span>
                        )}
                    </li>
                ))}
            </ul>
        </aside>
    );
}

export default Sidebar;