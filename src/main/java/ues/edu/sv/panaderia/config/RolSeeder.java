package ues.edu.sv.panaderia.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ues.edu.sv.panaderia.modelo.entity.Rol;
import ues.edu.sv.panaderia.repository.RolRepository;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class RolSeeder implements ApplicationRunner {

    private static final List<String> ROLES_BASE = List.of(
            Roles.ADMINISTRADOR,
            Roles.JEFE_PRODUCCION,
            Roles.BODEGUERO,
            Roles.CAJERO,
            Roles.DESPACHADOR,
            Roles.CLIENTE
    );

    private static final Map<String, String> RENOMBRADOS = Map.of(
            "ADMIN", Roles.ADMINISTRADOR,
            "PRODUCCION", Roles.JEFE_PRODUCCION
    );

    private final RolRepository rolRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        RENOMBRADOS.forEach((anterior, nuevo) -> rolRepository.findByNombre(anterior)
                .filter(rol -> rolRepository.findByNombre(nuevo).isEmpty())
                .ifPresent(rol -> {
                    rol.setNombre(nuevo);
                    log.info("Rol '{}' renombrado a '{}'", anterior, nuevo);
                }));

        ROLES_BASE.stream()
                .filter(nombre -> rolRepository.findByNombre(nombre).isEmpty())
                .forEach(nombre -> {
                    rolRepository.save(Rol.builder().nombre(nombre).build());
                    log.info("Rol '{}' creado", nombre);
                });
    }
}
