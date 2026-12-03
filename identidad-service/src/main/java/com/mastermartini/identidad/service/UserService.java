package com.mastermartini.identidad.service;

import com.mastermartini.identidad.Dto.RegisterRequestDto;
import com.mastermartini.identidad.exception.BadRequestException;
import com.mastermartini.identidad.exception.UnauthorizedException;
import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.security.Roles;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mastermartini.identidad.repository.UserRepository;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private HashService hashService;

    // Método para manejar el proceso de login
    public String login(String email, String password) {
        User user = userRepository.findByEmail(email);

        if (user == null || !Roles.esValido(user.getRole())) {
            throw new UnauthorizedException("Credenciales inválidas"); // Lanza 401
        }

        if (!hashService.matches(password, user.getPassword())) {
            throw new UnauthorizedException("Credenciales inválidas"); // Lanza 401
        }

        return jwtService.generateToken(user.getId(), email, user.getRole());
    }

    // Método para obtener el rol de un usuario a partir de su email
    public String getRole(String email) {
        User user = userRepository.findByEmail(email);
        return user.getRole();
    }

    // Registro público: el rol se define exclusivamente en el servidor.
    @Transactional
    public String register(RegisterRequestDto dto) {
        String email = dto.getEmail().trim();
        String nombre = dto.getNombre() == null ? "" : dto.getNombre().trim();
        if (nombre.isBlank()) {
            throw new BadRequestException("El nombre es obligatorio");
        }
        User existing = userRepository.findByEmail(email);
        if (existing != null) {
            throw new BadRequestException("El usuario con este email ya existe"); // Lanza 400
        }

        User user = new User();
        user.setEmail(email);
        user.setPassword(hashService.encode(dto.getPassword()));
        user.setRole(Roles.CLIENTE);
        user.setNombre(nombre);
        user.setTelefono(dto.getTelefono().trim());
        user.setTipoNegocio(dto.getTipoNegocio());
        userRepository.saveAndFlush(user);

        return "Usuario creado exitosamente!";
    }
}
