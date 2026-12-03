package com.mastermartini.identidad.controller;

import com.mastermartini.identidad.Dto.LoginRequestDto;
import com.mastermartini.identidad.Dto.RegisterRequestDto;
import com.mastermartini.identidad.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación", description = "API para inicio de sesión y registro de usuarios")
public class UserController {

    private final UserService userService;

    @Operation(summary = "Iniciar sesión", description = "Valida las credenciales del usuario y devuelve un token JWT.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Login exitoso, devuelve el token."),
            @ApiResponse(responseCode = "401", description = "Credenciales inválidas (contraseña o email incorrecto).", content = @Content)
    })
    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> login(@Valid @RequestBody LoginRequestDto dto) {
        // Si falla, el Service lanza UnauthorizedException y el GlobalExceptionHandler
        // devuelve el 401
        String token = userService.login(dto.getEmail(), dto.getPassword());

        Map<String, String> resp = new HashMap<>();
        resp.put("token", token);
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "Registrar un nuevo cliente", description = "Crea una cuenta CLIENTE con nombre, correo, teléfono, tipo de negocio y contraseña.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Cliente creado exitosamente."),
            @ApiResponse(responseCode = "400", description = "Error de validación o el email ya está registrado.", content = @Content)
    })
    @PostMapping("/register/cliente")
    public ResponseEntity<Map<String, String>> registerCliente(@Valid @RequestBody RegisterRequestDto dto) {
        // Si ya existe, el Service lanza BadRequestException y el
        // GlobalExceptionHandler devuelve el 400
        String resultado = userService.register(dto);

        Map<String, String> resp = new HashMap<>();
        resp.put("message", resultado);
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

}
