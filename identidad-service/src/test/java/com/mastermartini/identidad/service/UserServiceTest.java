package com.mastermartini.identidad.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.mastermartini.identidad.Dto.RegisterRequestDto;
import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.repository.UserRepository;
import com.mastermartini.identidad.exception.UnauthorizedException;
import com.mastermartini.identidad.exception.BadRequestException;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private HashService hashService;

    @InjectMocks
    private UserService userService;

    @Test
    void testLogin_Exito_RetornaToken() {
        // GIVEN
        User user = new User();
        user.setId(1L);
        user.setEmail("admin@mastermartini.cl");
        user.setPassword("hashed_123");
        user.setRole("ADMINISTRADOR");

        when(userRepository.findByEmail("admin@mastermartini.cl")).thenReturn(user);
        when(hashService.matches("123", "hashed_123")).thenReturn(true);
        when(jwtService.generateToken(1L, "admin@mastermartini.cl", "ADMINISTRADOR")).thenReturn("token_jwt_valido");

        // WHEN
        String token = userService.login("admin@mastermartini.cl", "123");

        // THEN
        assertEquals("token_jwt_valido", token);
        verify(hashService, times(1)).matches("123", "hashed_123");
    }

    @Test
    void testLogin_CredencialesInvalidas_LanzaExcepcion() {
        // GIVEN
        User user = new User();
        user.setEmail("admin@mastermartini.cl");
        user.setPassword("hashed_123");
        user.setRole("CLIENTE");

        when(userRepository.findByEmail("admin@mastermartini.cl")).thenReturn(user);
        when(hashService.matches("clave_falsa", "hashed_123")).thenReturn(false);

        // WHEN & THEN
        UnauthorizedException excepcion = assertThrows(UnauthorizedException.class, () -> {
            userService.login("admin@mastermartini.cl", "clave_falsa");
        });

        assertEquals("Credenciales inválidas", excepcion.getMessage());
    }

    @Test
    void testRegister_UsuarioNuevo_Exito() {
        // GIVEN
        when(userRepository.findByEmail("nuevo@mastermartini.cl")).thenReturn(null);
        when(hashService.encode("Clave123")).thenReturn("hashed_1234");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(i -> i.getArgument(0));

        // WHEN
        String resultado = userService.register(registro(" nuevo@mastermartini.cl ", "Clave123", " Juan Perez "));

        // THEN
        assertEquals("Usuario creado exitosamente!", resultado);
        ArgumentCaptor<User> guardado = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(1)).saveAndFlush(guardado.capture());
        assertEquals("nuevo@mastermartini.cl", guardado.getValue().getEmail());
        assertEquals("Juan Perez", guardado.getValue().getNombre());
        assertEquals("+56 912345678", guardado.getValue().getTelefono());
        assertEquals("Pastelería", guardado.getValue().getTipoNegocio());
        assertEquals("CLIENTE", guardado.getValue().getRole());
        assertEquals("hashed_1234", guardado.getValue().getPassword());
    }

    @Test
    void testRegister_UsuarioYaExiste_LanzaExcepcion() {
        // GIVEN
        User existente = new User();
        existente.setEmail("existente@mastermartini.cl");
        when(userRepository.findByEmail("existente@mastermartini.cl")).thenReturn(existente);

        // WHEN & THEN
        BadRequestException excepcion = assertThrows(BadRequestException.class, () -> {
            userService.register(registro("existente@mastermartini.cl", "Clave123", "Juan"));
        });

        assertEquals("El usuario con este email ya existe", excepcion.getMessage());
    }

    @Test
    void testRegister_NombreEnBlanco_LanzaExcepcion() {
        BadRequestException excepcion = assertThrows(BadRequestException.class,
                () -> userService.register(registro("a@mastermartini.cl", "Clave123", "   ")));
        assertEquals("El nombre es obligatorio", excepcion.getMessage());
    }

    @Test
    void testGetRole_DevuelveRolDelUsuario() {
        User user = new User();
        user.setRole("CLIENTE");
        when(userRepository.findByEmail("a@mastermartini.cl")).thenReturn(user);
        assertEquals("CLIENTE", userService.getRole("a@mastermartini.cl"));
    }

    private static RegisterRequestDto registro(String email, String password, String nombre) {
        RegisterRequestDto dto = new RegisterRequestDto();
        dto.setEmail(email);
        dto.setPassword(password);
        dto.setNombre(nombre);
        dto.setTelefono("+56 912345678");
        dto.setTipoNegocio("Pastelería");
        return dto;
    }
}
