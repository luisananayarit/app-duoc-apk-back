package com.mastermartini.identidad.service;

import com.mastermartini.identidad.Dto.PerfilResponseDto;
import com.mastermartini.identidad.Dto.PerfilPatchRequestDto;
import com.mastermartini.identidad.exception.ResourceNotFoundException;
import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PerfilService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PerfilResponseDto obtenerPerfil(long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("La cuenta no existe"));
        return toResponse(user);
    }

    @Transactional
    public PerfilResponseDto actualizarPerfil(long userId, PerfilPatchRequestDto dto) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("La cuenta no existe"));
        if (dto.getTelefono() != null) {
            user.setTelefono(dto.getTelefono().trim());
        }
        if (dto.getTipoNegocio() != null) {
            user.setTipoNegocio(dto.getTipoNegocio());
        }
        userRepository.saveAndFlush(user);
        return toResponse(user);
    }

    private PerfilResponseDto toResponse(User user) {
        return new PerfilResponseDto(user.getId(), user.getNombre(), user.getEmail(),
                user.getTelefono(), user.getTipoNegocio(), user.getRole());
    }
}
