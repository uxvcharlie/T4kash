package com.t4kash.api.communication.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** Hilos propios para el push: pocos, porque la instancia tiene poca memoria y conexiones. */
@Configuration
@EnableAsync
class PushExecutorConfig {
    static final String EXECUTOR = "pushExecutor";
    private static final Logger LOGGER = LoggerFactory.getLogger(PushExecutorConfig.class);

    /**
     * No es candidato por defecto: si no, reemplazaria al ejecutor general de Spring en cualquier
     * otro lugar que pida uno.
     */
    @Bean(name = EXECUTOR, defaultCandidate = false)
    ThreadPoolTaskExecutor pushExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("push-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(500);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        // Con la cola llena se pierde el push, no la operacion: el aviso sigue en la app.
        executor.setRejectedExecutionHandler((task, pool) ->
                LOGGER.warn("Se descarto una notificacion push: la cola de envio esta llena."));
        return executor;
    }
}
