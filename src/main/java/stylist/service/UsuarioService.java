package stylist.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stylist.dto.request.PerfilCuentaDtoRequest;
import stylist.dto.request.RegistroDtoRequest;
import stylist.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class UsuarioService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;

    public UsuarioService(UsuarioRepository repository, PasswordEncoder encoder) {
        this.repository = repository;
        this.encoder = encoder;
    }

    @Transactional
    public void registrar(RegistroDtoRequest request) {
        if (request == null || request.email() == null || !EMAIL.matcher(request.email().strip()).matches()
                || request.email().length() > 254) {
            throw new IllegalArgumentException("Introduce un correo electrónico válido.");
        }
        if (request.password() == null || request.password().length() < 10 || request.password().length() > 72) {
            throw new IllegalArgumentException("La contraseña debe tener entre 10 y 72 caracteres.");
        }
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (repository.existe(email)) throw new IllegalArgumentException("Ya existe una cuenta con ese correo.");
        repository.crear(email, encoder.encode(request.password()));
    }

    public PerfilCuentaDtoRequest obtenerPerfil(String email) {
        return repository.obtenerPerfil(email);
    }

    @Transactional
    public void guardarPerfil(String email, PerfilCuentaDtoRequest perfil) {
        if (perfil == null) throw new IllegalArgumentException("No se recibieron datos del perfil.");
        validarMedida(perfil.estatura(), "La estatura");
        validarMedida(perfil.pecho(), "El pecho");
        validarMedida(perfil.cintura(), "La cintura");
        validarMedida(perfil.cadera(), "La cadera");
        validarPresupuesto(perfil.presupuestoMinimo(), "El presupuesto mínimo");
        validarPresupuesto(perfil.presupuestoMaximo(), "El presupuesto máximo");
        if (perfil.monedaPresupuesto() != null
                && !java.util.Set.of("COP", "EUR").contains(perfil.monedaPresupuesto()))
            throw new IllegalArgumentException("La moneda del presupuesto debe ser COP o EUR.");
        if (perfil.presupuestoMinimo() != null && perfil.presupuestoMaximo() != null
                && perfil.presupuestoMinimo().compareTo(perfil.presupuestoMaximo()) > 0)
            throw new IllegalArgumentException("El presupuesto mínimo no puede superar el máximo.");
        maximo(perfil.tonoPiel(), 60, "El tono de piel");
        maximo(perfil.tipoCuerpo(), 40, "El tipo de cuerpo");
        maximo(perfil.subtono(), 30, "El subtono");
        maximo(perfil.colorimetria(), 40, "La colorimetría");
        maximo(perfil.ajuste(), 30, "El ajuste");
        maximo(perfil.notas(), 1000, "Las notas");
        repository.guardarPerfil(email, perfil);
    }

    private void validarMedida(BigDecimal value, String campo) {
        if (value != null && (value.compareTo(BigDecimal.valueOf(30)) < 0
                || value.compareTo(BigDecimal.valueOf(250)) > 0))
            throw new IllegalArgumentException(campo + " debe estar entre 30 y 250 cm.");
    }

    private void maximo(String value, int length, String campo) {
        if (value != null && value.length() > length)
            throw new IllegalArgumentException(campo + " supera el máximo de " + length + " caracteres.");
    }

    private void validarPresupuesto(BigDecimal value, String campo) {
        if (value != null && (value.signum() < 0 || value.compareTo(BigDecimal.valueOf(100_000_000)) > 0))
            throw new IllegalArgumentException(campo + " no es válido.");
    }
}
