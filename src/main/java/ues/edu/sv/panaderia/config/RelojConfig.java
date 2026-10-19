package ues.edu.sv.panaderia.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Reloj del establecimiento: las vigencias de promociones se evaluan con la fecha local de El Salvador. */
@Configuration
public class RelojConfig {

    public static final ZoneId ZONA_ESTABLECIMIENTO = ZoneId.of("America/El_Salvador");

    @Bean
    public Clock relojEstablecimiento() {
        return Clock.system(ZONA_ESTABLECIMIENTO);
    }
}
