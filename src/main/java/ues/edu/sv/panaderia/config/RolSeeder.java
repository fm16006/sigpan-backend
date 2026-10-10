package ues.edu.sv.panaderia.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import org.springframework.stereotype.Component;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.repository.RolRepository;

import java.util.List;

/**
 * Crea los roles base al arrancar si no existen.
 *
 * Sin esto el registro falla en una base nueva, porque la tabla roles arranca
 * vacia y no habria rol de cliente que asignar. Es idempotente: solo inserta
 * los que faltan, asi que no estorba si el equipo ya los creo a mano.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RolSeeder implements ApplicationRunner {

    private static final List<String> ROLES_BASE =
            List.of("ADMIN", "CAJERO", "PRODUCCION", "CLIENTE");

    private final RolRepository rolRepository;

    @Override
    public void run(ApplicationArguments args) {
        ROLES_BASE.stream()
                .filter(nombre -> rolRepository.findByNombre(nombre).isEmpty())
                .forEach(nombre -> {
                    rolRepository.save(Rol.builder().nombre(nombre).build());
                    log.info("Rol '{}' creado", nombre);
                });
    }
}
