package ues.edu.sv.panaderia.modelo.dto.response;

public record DireccionClienteResponse(Integer id, String alias, String direccion, String referencia,
                                       String telefono, boolean predeterminada) {
}
