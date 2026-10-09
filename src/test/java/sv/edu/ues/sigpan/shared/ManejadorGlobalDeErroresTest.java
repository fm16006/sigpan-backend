package sv.edu.ues.sigpan.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

class ManejadorGlobalDeErroresTest {

    private final ManejadorGlobalDeErrores manejador = new ManejadorGlobalDeErrores();

    @Test
    void devuelve500ConProblemDetailAnteUnErrorNoPrevisto() {
        ResponseEntity<ProblemDetail> respuesta = manejador.manejarErrorNoPrevisto(new RuntimeException("falla inesperada"));

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(respuesta.getBody()).isNotNull();
        assertThat(respuesta.getBody().getStatus()).isEqualTo(500);
    }

    @Test
    void devuelve400ConElDetalleDeLosCamposInvalidosCuandoFallaLaValidacion() throws NoSuchMethodException {
        BindingResult resultado = new BeanPropertyBindingResult(new Object(), "objetivo");
        resultado.addError(new FieldError("objetivo", "campo", "no puede estar vacío"));

        MethodParameter parametro = new MethodParameter(
                ManejadorGlobalDeErroresTest.class.getDeclaredMethod("metodoDePruebaConUnParametro", String.class), 0);
        MethodArgumentNotValidException excepcion = new MethodArgumentNotValidException(parametro, resultado);
        WebRequest peticion = new ServletWebRequest(new MockHttpServletRequest());

        ResponseEntity<Object> respuesta = manejador.handleMethodArgumentNotValid(
                excepcion, new HttpHeaders(), HttpStatus.BAD_REQUEST, peticion);

        assertThat(respuesta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ProblemDetail cuerpo = (ProblemDetail) respuesta.getBody();
        assertThat(cuerpo).isNotNull();
        assertThat(cuerpo.getProperties()).containsKey("errores");
    }

    @SuppressWarnings("unused")
    private void metodoDePruebaConUnParametro(String campo) {
    }
}
