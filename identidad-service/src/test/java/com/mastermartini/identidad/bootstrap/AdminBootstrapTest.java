package com.mastermartini.identidad.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.env.MockEnvironment;

import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.repository.UserRepository;
import com.mastermartini.identidad.service.HashService;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

class AdminBootstrapTest {

    private static final ValidatorFactory VALIDACION = Validation.buildDefaultValidatorFactory();

    private UserRepository userRepository;
    private HashService hashService;
    private AdminBootstrapService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        hashService = mock(HashService.class);
        service = new AdminBootstrapService(userRepository, hashService, VALIDACION.getValidator());
    }

    @AfterAll
    static void cerrar() {
        VALIDACION.close();
    }

    @Test
    void crearPrimero_SinAdministradores_CreaUno() {
        when(hashService.encode("Clave123")).thenReturn("hash");

        assertTrue(service.crearPrimero("admin@mastermartini.cl", "Vicente Briones", "Clave123"));

        ArgumentCaptor<User> guardado = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(guardado.capture());
        assertEquals("ADMINISTRADOR", guardado.getValue().getRole());
        assertEquals("hash", guardado.getValue().getPassword());
    }

    @Test
    void crearPrimero_YaHayAdministrador_NoHaceNada() {
        when(userRepository.existsByRole("ADMINISTRADOR")).thenReturn(true);

        assertFalse(service.crearPrimero("otro@mastermartini.cl", "Otro", "Clave123"));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearPrimero_CorreoExistente_NoLoConvierteEnAdmin() {
        when(userRepository.findByEmail("cliente@correo.com")).thenReturn(new User());

        assertFalse(service.crearPrimero("cliente@correo.com", "Cliente", "Clave123"));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearPrimero_DatosInvalidos_Rechaza() {
        assertThrows(IllegalArgumentException.class,
                () -> service.crearPrimero("no-es-correo", "Vicente", "Clave123"));
        assertThrows(IllegalArgumentException.class,
                () -> service.crearPrimero("admin@mastermartini.cl", "Vicente", "corta"));
    }

    @Test
    void entornoPermitido_LocalYRds() {
        assertTrue(AdminBootstrapRunner.entornoPermitido(
                entorno("jdbc:mysql://127.0.0.1:3306/master_martini_identidad")));
        assertTrue(AdminBootstrapRunner.entornoPermitido(entorno(
                "jdbc:mysql://mm-db.abc123.us-east-1.rds.amazonaws.com:3306/master_martini_identidad?sslMode=REQUIRED")));
    }

    @Test
    void entornoPermitido_RechazaConfiguracionesInseguras() {
        // Otra base
        assertFalse(AdminBootstrapRunner.entornoPermitido(entorno("jdbc:mysql://127.0.0.1:3306/otra_base")));
        // Expuesto a la red
        assertFalse(AdminBootstrapRunner.entornoPermitido(
                entorno("jdbc:mysql://127.0.0.1/master_martini_identidad").withProperty("server.address", "0.0.0.0")));
        // Registrado en Eureka (recibiría tráfico)
        assertFalse(AdminBootstrapRunner.entornoPermitido(
                entorno("jdbc:mysql://127.0.0.1/master_martini_identidad").withProperty("eureka.client.enabled", "true")));
        // Hibernate podría modificar el esquema
        assertFalse(AdminBootstrapRunner.entornoPermitido(
                entorno("jdbc:mysql://127.0.0.1/master_martini_identidad")
                        .withProperty("spring.jpa.hibernate.ddl-auto", "update")));
        // Perfil adicional
        MockEnvironment conOtroPerfil = entorno("jdbc:mysql://127.0.0.1/master_martini_identidad");
        conOtroPerfil.setActiveProfiles("bootstrap-admin", "prod");
        assertFalse(AdminBootstrapRunner.entornoPermitido(conOtroPerfil));
    }

    @Test
    void runner_EntornoPermitido_LlamaAlServicio() {
        AdminBootstrapService mockService = mock(AdminBootstrapService.class);
        when(mockService.crearPrimero(any(), any(), any())).thenReturn(true, false);
        AdminBootstrapRunner runner = new AdminBootstrapRunner(mockService,
                entorno("jdbc:mysql://127.0.0.1/master_martini_identidad"));

        runner.run(null); // creado
        runner.run(null); // omitido
        verify(mockService, org.mockito.Mockito.times(2)).crearPrimero(any(), any(), any());
    }

    @Test
    void runner_ErrorDelServicio_NoExponeDetalles() {
        AdminBootstrapService mockService = mock(AdminBootstrapService.class);
        when(mockService.crearPrimero(any(), any(), any())).thenThrow(new IllegalArgumentException("detalle interno"));
        AdminBootstrapRunner runner = new AdminBootstrapRunner(mockService,
                entorno("jdbc:mysql://127.0.0.1/master_martini_identidad"));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> runner.run(null));
        assertFalse(ex.getMessage().contains("detalle interno"));
    }

    @Test
    void runner_EntornoNoPermitido_SeDetiene() {
        AdminBootstrapService mockService = mock(AdminBootstrapService.class);
        AdminBootstrapRunner runner = new AdminBootstrapRunner(mockService, entorno("jdbc:mysql://x/otra"));

        assertThrows(IllegalStateException.class, () -> runner.run(null));
        verify(mockService, never()).crearPrimero(any(), any(), any());
    }

    private static MockEnvironment entorno(String url) {
        MockEnvironment env = new MockEnvironment()
                .withProperty("server.address", "127.0.0.1")
                .withProperty("eureka.client.enabled", "false")
                .withProperty("spring.datasource.url", url)
                .withProperty("spring.jpa.hibernate.ddl-auto", "validate");
        env.setActiveProfiles("bootstrap-admin");
        return env;
    }
}
