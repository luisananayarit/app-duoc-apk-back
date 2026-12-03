package com.mastermartini.identidad.esquema;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.repository.UserRepository;

/**
 * Comprueba que sql/02_crear_tabla_users.sql coincide con la entidad User:
 * Hibernate valida el esquema (igual que en producción con ddl-auto=validate)
 * y las restricciones del script rechazan datos inválidos.
 * Usa H2 en modo MySQL, sin depender de un MySQL instalado.
 */
@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:identidad;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=file:sql/02_crear_tabla_users.sql",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class EsquemaIdentidadTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void guardaYBuscaUnCliente() {
        userRepository.saveAndFlush(usuario("ana@correo.com", "CLIENTE", "Pastelería"));

        User encontrado = userRepository.findByEmail("ana@correo.com");
        assertEquals("Pastelería", encontrado.getTipoNegocio());
        assertEquals("+56 912345678", encontrado.getTelefono());
        assertTrue(userRepository.existsByRole("CLIENTE"));
        assertFalse(userRepository.existsByRole("ADMINISTRADOR"));
    }

    @Test
    void rechazaCorreoDuplicado() {
        userRepository.saveAndFlush(usuario("dup@correo.com", "CLIENTE", "Otro"));
        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(usuario("dup@correo.com", "CLIENTE", "Otro")));
    }

    @Test
    void rechazaRolInexistente() {
        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(usuario("v@correo.com", "VENDEDOR", null)));
    }

    @Test
    void rechazaTipoDeNegocioFueraDeLaLista() {
        assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(usuario("f@correo.com", "CLIENTE", "Ferretería")));
    }

    private static User usuario(String email, String rol, String tipoNegocio) {
        User u = new User();
        u.setEmail(email);
        u.setPassword("hash");
        u.setRole(rol);
        u.setNombre("Ana Pérez");
        u.setTelefono("+56 912345678");
        u.setTipoNegocio(tipoNegocio);
        return u;
    }
}
