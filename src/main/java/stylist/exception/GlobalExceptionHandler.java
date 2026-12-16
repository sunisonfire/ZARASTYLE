package stylist.exception;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import stylist.dto.response.ErrorDtoResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorDtoResponse> datoInvalido(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(new ErrorDtoResponse(e.getMessage()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorDtoResponse> credencialesInvalidas() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(new ErrorDtoResponse("El correo o la contraseña no son correctos."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorDtoResponse> conflictoDeDatos() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorDtoResponse("El registro entra en conflicto con un dato existente."));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorDtoResponse> datosNoDisponibles() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorDtoResponse("El catálogo no está disponible en este momento."));
    }
}
