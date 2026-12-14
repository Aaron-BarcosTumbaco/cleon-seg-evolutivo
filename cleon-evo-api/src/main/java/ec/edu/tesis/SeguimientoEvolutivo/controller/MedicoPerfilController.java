package ec.edu.tesis.SeguimientoEvolutivo.controller;

import ec.edu.tesis.SeguimientoEvolutivo.dto.MedicoPerfilDTO;
import ec.edu.tesis.SeguimientoEvolutivo.service.MedicoPerfilService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/medico")
public class MedicoPerfilController {

    private final MedicoPerfilService medicoPerfilService;

    public MedicoPerfilController(MedicoPerfilService medicoPerfilService) {
        this.medicoPerfilService = medicoPerfilService;
    }

    @GetMapping("/identidad")
    public ResponseEntity<Map<String, String>> identidad(Authentication authentication) {
        return ResponseEntity.ok(Map.of("username", authentication.getName()));
    }

    @GetMapping("/me")
    public ResponseEntity<MedicoPerfilDTO> miPerfil(Authentication authentication, HttpServletRequest request) {
        String jwt = extraerJwt(request);
        MedicoPerfilDTO perfil = medicoPerfilService.obtenerMiPerfil(authentication.getName(), jwt);
        return ResponseEntity.ok(perfil);
    }

    private String extraerJwt(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7);
        }

        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            return Arrays.stream(cookies)
                    .filter(cookie -> "SEGUIMIENTO_JWT".equals(cookie.getName()))
                    .map(Cookie::getValue)
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No se encontró el JWT"));
        }

        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No se encontró el JWT");
    }
}