package ues.edu.sv.panaderia.excepcion;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import ues.edu.sv.panaderia.modelo.dto.response.ErrorResponse;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class ManejadorExcepciones {

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> noEncontrado(RecursoNoEncontradoException ex) {
        return respuesta(HttpStatus.NOT_FOUND, ex.getMessage(), "NOT_FOUND");
    }

    @ExceptionHandler(ExistenciaInsuficienteException.class)
    public ResponseEntity<ErrorResponse> existenciaInsuficiente(ExistenciaInsuficienteException ex) {
        return ResponseEntity.badRequest().body(ErrorResponse.builder().message(ex.getMessage())
                .code("EXISTENCIA_INSUFICIENTE").faltantes(ex.getFaltantes()).build());
    }

    @ExceptionHandler(SolicitudInvalidaException.class)
    public ResponseEntity<ErrorResponse> invalida(SolicitudInvalidaException ex) {
        return respuesta(HttpStatus.BAD_REQUEST, ex.getMessage(), "BAD_REQUEST");
    }

    @ExceptionHandler(ParametrosInvalidosException.class)
    public ResponseEntity<ErrorResponse> parametrosInvalidos(ParametrosInvalidosException ex) {
        return ResponseEntity.badRequest().body(
                ErrorResponse.builder()
                        .message(ex.getMessage())
                        .code("BAD_REQUEST")
                        .errors(ex.getErrores())
                        .build());
    }

    @ExceptionHandler(TotalCambioException.class)
    public ResponseEntity<ErrorResponse> totalCambio(TotalCambioException ex) {
        return respuesta(HttpStatus.CONFLICT, ex.getMessage(), "TOTAL_CAMBIO");
    }

    @ExceptionHandler(InsumosInsuficientesException.class)
    public ResponseEntity<ErrorResponse> insumosInsuficientes(InsumosInsuficientesException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ErrorResponse.builder().message(ex.getMessage())
                .code("INSUMOS_INSUFICIENTES").faltantes(ex.getFaltantes()).build());
    }

    @ExceptionHandler(ConflictoException.class)
    public ResponseEntity<ErrorResponse> conflicto(ConflictoException ex) {
        return respuesta(HttpStatus.CONFLICT, ex.getMessage(), "CONFLICT");
    }

    @ExceptionHandler(NoAutenticadoException.class)
    public ResponseEntity<ErrorResponse> noAutenticado(NoAutenticadoException ex) {
        return respuesta(HttpStatus.UNAUTHORIZED, ex.getMessage(), "UNAUTHORIZED");
    }

    @ExceptionHandler(CuentaBloqueadaException.class)
    public ResponseEntity<ErrorResponse> cuentaBloqueada(CuentaBloqueadaException ex) {
        return respuesta(HttpStatus.LOCKED, ex.getMessage(), "LOCKED");
    }

    @ExceptionHandler(AccesoDenegadoException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccesoDenegadoException ex) {
        return respuesta(HttpStatus.FORBIDDEN, ex.getMessage(), "FORBIDDEN");
    }

    @ExceptionHandler(ServicioNoDisponibleException.class)
    public ResponseEntity<ErrorResponse> noDisponible(ServicioNoDisponibleException ex) {
        log.error("Dependencia externa no disponible: {}", ex.getMessage());
        return respuesta(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), "SERVICE_UNAVAILABLE");
    }

    @ExceptionHandler(ValidacionCamposException.class)
    public ResponseEntity<ErrorResponse> validacionCampos(ValidacionCamposException ex) {
        return ResponseEntity.unprocessableEntity().body(
                ErrorResponse.builder()
                        .message(ex.getMessage())
                        .code("VALIDATION")
                        .errors(ex.getErrores())
                        .build()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validacion(MethodArgumentNotValidException ex) {
        Map<String, String> errores = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errores.put(e.getField(), e.getDefaultMessage()));

        return ResponseEntity.unprocessableEntity().body(
                ErrorResponse.builder()
                        .message("Revisa los datos ingresados.")
                        .code("VALIDATION")
                        .errors(errores)
                        .build()
        );
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> rutaInexistente(NoResourceFoundException ex) {
        return respuesta(HttpStatus.NOT_FOUND,
                "La ruta /" + ex.getResourcePath() + " no existe. Consulta la documentacion en /swagger-ui.html",
                "ROUTE_NOT_FOUND");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> metodoNoPermitido(HttpRequestMethodNotSupportedException ex) {
        return respuesta(HttpStatus.METHOD_NOT_ALLOWED,
                "El metodo " + ex.getMethod() + " no esta permitido en esta ruta.",
                "METHOD_NOT_ALLOWED");
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MissingRequestCookieException.class})
    public ResponseEntity<ErrorResponse> faltaDato(Exception ex) {
        return respuesta(HttpStatus.BAD_REQUEST, "Falta un dato obligatorio en la solicitud.", "BAD_REQUEST");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> tipoInvalido(MethodArgumentTypeMismatchException ex) {
        return respuesta(HttpStatus.BAD_REQUEST,
                "El valor de '" + ex.getName() + "' no es valido.", "BAD_REQUEST");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> cuerpoInvalido(HttpMessageNotReadableException ex) {
        return respuesta(HttpStatus.BAD_REQUEST, "El cuerpo de la solicitud no es un JSON valido.", "BAD_REQUEST");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> archivoGrande(MaxUploadSizeExceededException ex) {
        return respuesta(HttpStatus.PAYLOAD_TOO_LARGE, "La imagen supera el tamano permitido.", "FILE_TOO_LARGE");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> integridad(DataIntegrityViolationException ex) {
        log.warn("Violacion de integridad: {}", ex.getMostSpecificCause().getMessage());
        return respuesta(HttpStatus.CONFLICT,
                "La operacion choca con datos existentes o relacionados.", "CONFLICT");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> sinPermisos(AccessDeniedException ex) {
        return respuesta(HttpStatus.FORBIDDEN, "No tienes permisos para esta accion.", "FORBIDDEN");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> sinSesion(AuthenticationException ex) {
        return respuesta(HttpStatus.UNAUTHORIZED, "Debes iniciar sesion.", "UNAUTHORIZED");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> conEstado(ResponseStatusException ex) {
        HttpStatus estado = HttpStatus.valueOf(ex.getStatusCode().value());
        return respuesta(estado, ex.getReason() != null ? ex.getReason() : estado.getReasonPhrase(), estado.name());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> inesperado(Exception ex) {
        log.error("Error no controlado", ex);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocurrio un error inesperado. Intenta de nuevo.", "INTERNAL_ERROR");
    }

    private ResponseEntity<ErrorResponse> respuesta(HttpStatus estado, String mensaje, String codigo) {
        return ResponseEntity.status(estado).body(
                ErrorResponse.builder().message(mensaje).code(codigo).build()
        );
    }
}
