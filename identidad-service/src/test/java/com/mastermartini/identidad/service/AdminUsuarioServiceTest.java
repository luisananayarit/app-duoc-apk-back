package com.mastermartini.identidad.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.mastermartini.identidad.Dto.AdminUsuarioRequestDto;
import com.mastermartini.identidad.Dto.AdminUsuarioResponseDto;
import com.mastermartini.identidad.exception.BadRequestException;
import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminUsuarioServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private HashService hashService;
    @InjectMocks
    private AdminUsuarioService service;

    @Test
    void listarUsuarios_DevuelveDatosSinContrasena() {
        when(userRepository.findAll()).thenReturn(List.of(usuario(1L, "Ana", "ana@correo.com", "CLIENTE")));

        List<AdminUsuarioResponseDto> lista = service.listarUsuarios();

        assertEquals(1, lista.size());
        assertEquals("ana@correo.com", lista.get(0).getEmail());
        assertEquals("CLIENTE", lista.get(0).getRole());
    }

    @Test
    void obtenerUsuario_ExisteYNoExiste() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(usuario(1L, "Ana", "ana@correo.com", "CLIENTE")));
        when(userRepository.findById(2L)).thenReturn(Optional.empty());

        assertEquals("Ana", service.obtenerUsuario(1L).orElseThrow().getNombre());
        assertTrue(service.obtenerUsuario(2L).isEmpty());
    }

    @Test
    void crearUsuario_Administrador_GuardaConContrasenaCifrada() {
        when(userRepository.findByEmail("admin2@mastermartini.cl")).thenReturn(null);
        when(hashService.encode("Clave123")).thenReturn("hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId(7L);
            return u;
        });

        AdminUsuarioResponseDto creado = service.crearUsuario(solicitud("admin2@mastermartini.cl", "ADMINISTRADOR"));

        assertEquals(7L, creado.getId());
        assertEquals("ADMINISTRADOR", creado.getRole());
    }

    @Test
    void crearUsuario_RolNoPermitido_Rechaza() {
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.crearUsuario(solicitud("x@correo.com", "CLIENTE")));
        assertEquals("El rol debe ser ADMINISTRADOR", ex.getMessage());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void crearUsuario_CorreoExistente_Rechaza() {
        when(userRepository.findByEmail("ana@correo.com")).thenReturn(new User());
        assertThrows(BadRequestException.class,
                () -> service.crearUsuario(solicitud("ana@correo.com", "ADMINISTRADOR")));
        verify(userRepository, never()).saveAndFlush(any());
    }

    private static AdminUsuarioRequestDto solicitud(String email, String rol) {
        AdminUsuarioRequestDto dto = new AdminUsuarioRequestDto();
        dto.setNombre("Admin Dos");
        dto.setEmail(email);
        dto.setPassword("Clave123");
        dto.setRole(rol);
        return dto;
    }

    static User usuario(Long id, String nombre, String email, String rol) {
        User u = new User();
        u.setId(id);
        u.setNombre(nombre);
        u.setEmail(email);
        u.setRole(rol);
        u.setPassword("hash");
        return u;
    }
}
