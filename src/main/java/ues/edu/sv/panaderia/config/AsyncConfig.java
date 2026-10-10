package ues.edu.sv.panaderia.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Hilos para el envio de correos. Sin esto la respuesta del registro esperaria a
 * que Azure confirme el envio.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean("correoExecutor")
    public TaskExecutor correoExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(5);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("correo-");
        executor.initialize();
        return executor;
    }
}
