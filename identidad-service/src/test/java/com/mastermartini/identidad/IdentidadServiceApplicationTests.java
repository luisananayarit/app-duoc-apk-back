package com.mastermartini.identidad;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("Deshabilitado para no requerir conexión a BD durante los tests unitarios")
class IdentidadServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}