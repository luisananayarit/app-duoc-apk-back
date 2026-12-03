package com.mastermartini.identidad.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.mastermartini.identidad.Dto.PerfilPatchRequestDto;
import com.mastermartini.identidad.Dto.PerfilResponseDto;
import com.mastermartini.identidad.exception.ResourceNotFoundException;
import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PerfilServiceTest {

    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private PerfilService service;

    @Test
    void obtenerPerfil_IncluyeTipoDeNegocioYRol() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(cliente()));

        PerfilResponseDto perfil = service.obtenerPerfil(3L);

        assertEquals("Ana", perfil.getNombre());
        assertEquals("+56 912345678", perfil.getTelefono());
        assertEquals("Pastelería", perfil.getTipoNegocio());
        assertEquals("CLIENTE", perfil.getRole());
    }

    @Test
    void obtenerPerfil_CuentaInexistente_Lanza404() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.obtenerPerfil(9L));
    }

    @Test
    void actualizarPerfil_CambiaSoloLosCamposEnviados() {
        User user = cliente();
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));
        PerfilPatchRequestDto dto = new PerfilPatchRequestDto();
        dto.setTipoNegocio("Chocolatería");

        PerfilResponseDto perfil = service.actualizarPerfil(3L, dto);

        assertEquals("Chocolatería", perfil.getTipoNegocio());
        assertEquals("+56 912345678", perfil.getTelefono());
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    void actualizarPerfil_Telefono() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(cliente()));
        PerfilPatchRequestDto dto = new PerfilPatchRequestDto();
        dto.setTelefono(" +56 987654321 ");

        assertEquals("+56 987654321", service.actualizarPerfil(3L, dto).getTelefono());
    }

    @Test
    void actualizarPerfil_CuentaInexistente_Lanza404() {
        when(userRepository.findById(9L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.actualizarPerfil(9L, new PerfilPatchRequestDto()));
    }

    private static User cliente() {
        User u = AdminUsuarioServiceTest.usuario(3L, "Ana", "ana@correo.com", "CLIENTE");
        u.setTelefono("+56 912345678");
        u.setTipoNegocio("Pastelería");
        return u;
    }
}
