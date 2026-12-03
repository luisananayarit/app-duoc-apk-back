package com.mastermartini.identidad.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.mastermartini.identidad.Dto.AdminUsuarioRequestDto;
import com.mastermartini.identidad.Dto.AdminUsuarioResponseDto;
import com.mastermartini.identidad.Dto.PerfilPatchRequestDto;
import com.mastermartini.identidad.Dto.PerfilResponseDto;
import com.mastermartini.identidad.exception.GlobalExceptionHandler;
import com.mastermartini.identidad.exception.UnauthorizedException;
import com.mastermartini.identidad.service.AdminUsuarioService;
import com.mastermartini.identidad.service.PerfilService;

@ExtendWith(MockitoExtension.class)
class PerfilYAdminControllerTest {

    @Mock
    private PerfilService perfilService;
    @Mock
    private AdminUsuarioService adminUsuarioService;

    private final PerfilResponseDto perfil =
            new PerfilResponseDto(5L, "Ana", "ana@correo.com", "+56 912345678", "Pastelería", "CLIENTE");

    @Test
    void perfil_ConTokenValido_UsaElIdDelToken() {
        PerfilController controller = new PerfilController(perfilService);
        when(perfilService.obtenerPerfil(5L)).thenReturn(perfil);
        when(perfilService.actualizarPerfil(anyLong(), any(PerfilPatchRequestDto.class))).thenReturn(perfil);

        assertEquals("Ana", controller.obtenerMiPerfil(token(5L)).getNombre());
        assertEquals("Pastelería",
                controller.actualizarMiPerfil(token(5L), new PerfilPatchRequestDto()).getTipoNegocio());
    }

    @Test
    void perfil_TokenSinIdValido_Rechaza() {
        PerfilController controller = new PerfilController(perfilService);
        assertThrows(UnauthorizedException.class, () -> controller.obtenerMiPerfil(token(-1L)));
        assertThrows(UnauthorizedException.class,
                () -> controller.actualizarMiPerfil(token(0L), new PerfilPatchRequestDto()));
    }

    @Test
    void admin_ListarConsultarYCrear() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminUsuarioController(adminUsuarioService))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        AdminUsuarioResponseDto admin =
                new AdminUsuarioResponseDto(1L, "Vicente", "admin@mastermartini.cl", "ADMINISTRADOR");
        when(adminUsuarioService.listarUsuarios()).thenReturn(List.of(admin));
        when(adminUsuarioService.obtenerUsuario(1L)).thenReturn(Optional.of(admin));
        when(adminUsuarioService.obtenerUsuario(2L)).thenReturn(Optional.empty());
        when(adminUsuarioService.crearUsuario(any(AdminUsuarioRequestDto.class))).thenReturn(admin);

        mvc.perform(get("/api/v1/admin/usuarios")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("ADMINISTRADOR"));
        mvc.perform(get("/api/v1/admin/usuarios/1")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/usuarios/2")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/admin/usuarios").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Vicente\",\"email\":\"admin@mastermartini.cl\","
                        + "\"password\":\"Clave123\",\"role\":\"ADMINISTRADOR\"}"))
                .andExpect(status().isCreated());
        // El rol VENDEDOR ya no existe.
        mvc.perform(post("/api/v1/admin/usuarios").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"X\",\"email\":\"x@correo.com\","
                        + "\"password\":\"Clave123\",\"role\":\"VENDEDOR\"}"))
                .andExpect(status().isBadRequest());
    }

    private static Jwt token(long userId) {
        return Jwt.withTokenValue("t").header("alg", "HS256")
                .claim("userId", userId).claim("role", "CLIENTE")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
    }
}
