package ues.edu.sv.panaderia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import ues.edu.sv.panaderia.config.RelojConfig;

import java.util.TimeZone;

@SpringBootApplication
public class PanaderiaApplication {

	public static void main(String[] args) {
		// Todo LocalDateTime.now() usa la hora del establecimiento, aunque el servidor corra en UTC.
		TimeZone.setDefault(TimeZone.getTimeZone(RelojConfig.ZONA_ESTABLECIMIENTO));
		SpringApplication.run(PanaderiaApplication.class, args);
	}

}
