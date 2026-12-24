package com.t4kash.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

import java.util.TimeZone;

// Sin usuario en memoria por defecto: la autenticacion es por token de sesion.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class T4kashApiApplication {
    /**
     * Las fechas se guardan y viajan sin zona y significan hora de Nicaragua. Las pruebas y el
     * contenedor fijan la misma zona con -Duser.timezone (pom.xml y Dockerfile).
     */
    static final String TIME_ZONE = "America/Managua";

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(TIME_ZONE));
        SpringApplication.run(T4kashApiApplication.class, args);
    }
}
