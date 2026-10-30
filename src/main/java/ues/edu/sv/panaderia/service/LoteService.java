package ues.edu.sv.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ues.edu.sv.panaderia.modelo.entity.LoteMateriaPrima;
import ues.edu.sv.panaderia.modelo.entity.MateriaPrima;
import ues.edu.sv.panaderia.repository.LoteMateriaPrimaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** HU-65 y HU-67: existencia por lote; las salidas toman primero lo que vence antes. */
@Service
@RequiredArgsConstructor
public class LoteService {

    private static final int LARGO_MAXIMO = 255;

    private final LoteMateriaPrimaRepository loteRepository;

    /** Crea el lote de una entrada y devuelve su etiqueta para el kardex. */
    public String entrada(MateriaPrima materia, BigDecimal cantidad, String numero, LocalDate vencimiento,
                          Integer compraDetalleId) {

        LoteMateriaPrima lote = loteRepository.save(LoteMateriaPrima.builder()
                .materiaPrima(materia)
                .numero(numero == null || numero.isBlank() ? null : numero.trim())
                .fechaVencimiento(vencimiento)
                .compraDetalleId(compraDetalleId)
                .cantidadInicial(cantidad)
                .cantidad(cantidad)
                .build());
        return lote.etiqueta();
    }

    /** Descuenta la salida de los lotes por vencimiento y devuelve de cuales salio. */
    public String salida(MateriaPrima materia, BigDecimal cantidad) {

        List<String> usados = new ArrayList<>();
        BigDecimal pendiente = cantidad;
        for (LoteMateriaPrima lote : loteRepository.disponiblesParaSalida(materia.getId())) {
            if (pendiente.signum() <= 0) {
                break;
            }
            BigDecimal tomado = pendiente.min(lote.getCantidad());
            lote.setCantidad(lote.getCantidad().subtract(tomado));
            pendiente = pendiente.subtract(tomado);
            usados.add(lote.etiqueta() + " x " + tomado.stripTrailingZeros().toPlainString());
        }
        if (pendiente.signum() > 0) {
            usados.add("sin lote x " + pendiente.stripTrailingZeros().toPlainString());
        }
        return recortar(String.join("; ", usados));
    }

    static String recortar(String texto) {
        return texto.length() <= LARGO_MAXIMO ? texto : texto.substring(0, LARGO_MAXIMO - 1) + "…";
    }
}
