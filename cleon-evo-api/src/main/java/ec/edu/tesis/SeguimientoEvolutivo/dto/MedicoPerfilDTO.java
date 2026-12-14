package ec.edu.tesis.SeguimientoEvolutivo.dto;

public record MedicoPerfilDTO(
        Long id,
        String username,
        String cedula,
        String nombreCompleto,
        String especialidad,
        String telefono,
        String correo,
        Boolean activo
) {
}