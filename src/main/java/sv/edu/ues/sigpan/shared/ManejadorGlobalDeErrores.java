package sv.edu.ues.sigpan.shared;

import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Errores en formato RFC 7807 (ProblemDetail). Los paquetes de dominio agregan aquí sus
 * propios manejadores cuando definan excepciones de negocio; este andamiaje solo cubre lo
 * genérico: validación de entrada y el 500 de último recurso.
 */
@RestControllerAdvice
public class ManejadorGlobalDeErrores extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException excepcion,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        ProblemDetail detalle = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Uno o más campos no pasaron la validación");
        detalle.setTitle("Solicitud inválida");
        detalle.setProperty("errores", excepcion.getBindingResult().getFieldErrors().stream()
                .map(error -> "%s: %s".formatted(error.getField(), mensajeDe(error)))
                .toList());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(detalle);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> manejarErrorNoPrevisto(Exception excepcion) {
        ProblemDetail detalle = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado");
        detalle.setTitle("Error interno");
        detalle.setType(URI.create("about:blank"));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(detalle);
    }

    private static String mensajeDe(FieldError error) {
        return error.getDefaultMessage() != null ? error.getDefaultMessage() : "valor inválido";
    }
}
