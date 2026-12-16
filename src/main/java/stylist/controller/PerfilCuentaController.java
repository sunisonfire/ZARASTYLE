package stylist.controller;

import org.springframework.web.bind.annotation.*;
import stylist.dto.request.PerfilCuentaDtoRequest;
import stylist.service.UsuarioService;

import java.security.Principal;

@RestController
@RequestMapping("/api/perfil")
public class PerfilCuentaController {
    private final UsuarioService usuarios;

    public PerfilCuentaController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public PerfilCuentaDtoRequest obtener(Principal principal) {
        return usuarios.obtenerPerfil(principal.getName());
    }

    @PutMapping
    public void guardar(Principal principal, @RequestBody PerfilCuentaDtoRequest perfil) {
        usuarios.guardarPerfil(principal.getName(), perfil);
    }
}
