package stylist.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.web.csrf.CsrfToken;
import java.util.Map;
import stylist.dto.request.RegistroDtoRequest;
import stylist.dto.response.UsuarioDtoResponse;
import stylist.service.UsuarioService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UsuarioService usuarios;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contextRepository;

    public AuthController(UsuarioService usuarios, AuthenticationManager authenticationManager,
                          SecurityContextRepository contextRepository) {
        this.usuarios = usuarios;
        this.authenticationManager = authenticationManager;
        this.contextRepository = contextRepository;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @PostMapping("/registro")
    public ResponseEntity<Void> registrar(@RequestBody RegistroDtoRequest request) {
        usuarios.registrar(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public UsuarioDtoResponse login(@RequestBody RegistroDtoRequest request,
            HttpServletRequest servletRequest, HttpServletResponse servletResponse) {
        if (request == null || request.email() == null || request.password() == null)
            throw new IllegalArgumentException("Introduce correo y contraseña.");
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.email().strip().toLowerCase(), request.password()));
        if (servletRequest.getSession(false) != null) servletRequest.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, servletRequest, servletResponse);
        return new UsuarioDtoResponse(authentication.getName(),
            authentication.getAuthorities().stream().findFirst().map(a -> a.getAuthority()).orElse("ROLE_USER"));
    }

    @GetMapping("/me")
    public ResponseEntity<UsuarioDtoResponse> actual(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) return ResponseEntity.noContent().build();
        String role = authentication.getAuthorities().stream().findFirst()
            .map(a -> a.getAuthority()).orElse("ROLE_USER");
        return ResponseEntity.ok(new UsuarioDtoResponse(authentication.getName(), role));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        contextRepository.saveContext(SecurityContextHolder.createEmptyContext(), request, response);
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        return ResponseEntity.noContent().build();
    }
}
