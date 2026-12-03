package com.mastermartini.identidad.bootstrap;

import java.util.Arrays;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Profile("bootstrap-admin")
@ConditionalOnProperty(name = "bootstrap.admin.enabled", havingValue = "true", matchIfMissing = false)
@RequiredArgsConstructor
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(AdminBootstrapRunner.class);
    private final AdminBootstrapService bootstrapService;
    private final Environment environment;

    @Override
    public void run(ApplicationArguments args) {
        if (!entornoPermitido(environment)) {
            throw new IllegalStateException(
                    "Inicialización administrativa permitida solo con el procedimiento documentado (deploy/admin-bootstrap)");
        }

        try {
            boolean created = bootstrapService.crearPrimero(
                    System.getenv("BOOTSTRAP_ADMIN_EMAIL"),
                    System.getenv("BOOTSTRAP_ADMIN_NOMBRE"),
                    System.getenv("BOOTSTRAP_ADMIN_PASSWORD"));
            logger.info(created
                    ? "Inicialización administrativa completada."
                    : "Inicialización omitida: cuenta existente o administrador ya presente. No se modificaron cuentas.");
        } catch (RuntimeException e) {
            // No incluir causas SQL, DTO, credenciales ni valores rechazados en el error de arranque.
            throw new IllegalStateException(
                    "No se pudo inicializar el administrador. Revisar los datos (contraseña: 6 a 72 bytes con letra y número) y la conexión; no se sobrescriben cuentas.");
        }
    }

    /**
     * Ejecución temporal y aislada: solo el perfil bootstrap-admin, escuchando en loopback,
     * sin registrarse en Eureka (no recibe tráfico) y contra la base de Identidad
     * (local o RDS) con el esquema validado, nunca creado por Hibernate.
     */
    static boolean entornoPermitido(Environment environment) {
        return Arrays.equals(environment.getActiveProfiles(), new String[] { "bootstrap-admin" })
                && "127.0.0.1".equals(environment.getProperty("server.address"))
                && "false".equals(environment.getProperty("eureka.client.enabled"))
                && environment.getProperty("spring.datasource.url", "").matches(
                        "^jdbc:mysql://[A-Za-z0-9.-]+(?::[0-9]+)?/master_martini_identidad(?:\\?.*)?$")
                && "validate".equals(environment.getProperty("spring.jpa.hibernate.ddl-auto"));
    }
}
