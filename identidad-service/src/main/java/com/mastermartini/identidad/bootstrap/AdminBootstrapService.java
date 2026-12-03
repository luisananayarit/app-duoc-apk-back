package com.mastermartini.identidad.bootstrap;

import com.mastermartini.identidad.Dto.AdminUsuarioRequestDto;
import com.mastermartini.identidad.model.User;
import com.mastermartini.identidad.repository.UserRepository;
import com.mastermartini.identidad.security.Roles;
import com.mastermartini.identidad.service.HashService;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("bootstrap-admin")
@ConditionalOnProperty(name = "bootstrap.admin.enabled", havingValue = "true", matchIfMissing = false)
@RequiredArgsConstructor
public class AdminBootstrapService {

    private final UserRepository userRepository;
    private final HashService hashService;
    private final Validator validator;

    @Transactional
    public boolean crearPrimero(String email, String nombre, String password) {
        // Mismas reglas que el alta de administradores desde la API.
        AdminUsuarioRequestDto dto = new AdminUsuarioRequestDto();
        dto.setEmail(email);
        dto.setNombre(nombre);
        dto.setPassword(password);
        dto.setRole(Roles.ADMINISTRADOR);
        if (!validator.validate(dto).isEmpty()) {
            throw new IllegalArgumentException("Datos de inicialización inválidos");
        }

        // Nunca sobrescribir, elevar un CLIENTE ni crear más personal mediante este mecanismo.
        if (userRepository.findByEmail(email) != null
                || userRepository.existsByRole(Roles.ADMINISTRADOR)) {
            return false;
        }

        User user = new User();
        user.setEmail(email);
        user.setNombre(nombre);
        user.setPassword(hashService.encode(password));
        user.setRole(Roles.ADMINISTRADOR);
        userRepository.saveAndFlush(user);
        return true;
    }
}
