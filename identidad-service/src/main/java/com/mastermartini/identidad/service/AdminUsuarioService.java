package com.mastermartini.identidad.service;

import com.mastermartini.identidad.Dto.AdminUsuarioRequestDto;
import com.mastermartini.identidad.Dto.AdminUsuarioResponseDto;
import com.mastermartini.identidad.exception.BadRequestException;
import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.repository.UserRepository;
import com.mastermartini.identidad.security.Roles;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminUsuarioService {

    private final UserRepository userRepository;
    private final HashService hashService;

    @Transactional(readOnly = true)
    public List<AdminUsuarioResponseDto> listarUsuarios() {
        return userRepository.findAll().stream()
                .map(user -> new AdminUsuarioResponseDto(user.getId(), user.getNombre(),
                        user.getEmail(), user.getRole()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<AdminUsuarioResponseDto> obtenerUsuario(Long id) {
        return userRepository.findById(id)
                .map(user -> new AdminUsuarioResponseDto(user.getId(), user.getNombre(),
                        user.getEmail(), user.getRole()));
    }

    @Transactional
    public AdminUsuarioResponseDto crearUsuario(AdminUsuarioRequestDto dto) {
        if (!Roles.ADMINISTRADOR.equals(dto.getRole())) {
            throw new BadRequestException("El rol debe ser ADMINISTRADOR");
        }
        if (userRepository.findByEmail(dto.getEmail()) != null) {
            throw new BadRequestException("El usuario con este email ya existe");
        }

        User user = new User();
        user.setNombre(dto.getNombre());
        user.setEmail(dto.getEmail());
        user.setPassword(hashService.encode(dto.getPassword()));
        user.setRole(dto.getRole());
        // UNIQUE y el handler de integridad cubren también correos concurrentes.
        User created = userRepository.saveAndFlush(user);
        return new AdminUsuarioResponseDto(created.getId(), created.getNombre(),
                created.getEmail(), created.getRole());
    }
}
