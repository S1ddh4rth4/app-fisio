package com.fisitec.appfisio.service;

import com.fisitec.appfisio.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

/**
 * Servicio encargado del flujo de autenticación, registro y verificación de
 * sesiones.
 * Coordina el cifrado de contraseñas, tokens JWT y autenticación en dos
 * factores (2FA).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserService userService;
    private final JwtService jwtService;
    private final MfaService mfaService;
    private final EmailService emailService;

    /**
     * Registra un nuevo usuario validando que no existan duplicados.
     * 
     * @param username Nombre de usuario único.
     * @param email    Correo electrónico único.
     * @param password Contraseña en texto plano (se cifra con BCrypt antes de
     *                 guardar).
     * @param role     Rol del sistema asignado.
     * @return Entidad del usuario persistida.
     */
    public User register(String username, String email, String password, String role) {
        return register(username, email, password, role, null);
    }

    public User register(String username, String email, String password, String role, String fullName) {
        // Validación de unicidad de usuario y correo
        if (userService.existsByUsername(username)) {
            throw new IllegalArgumentException("El nombre de usuario ya está en uso: " + username);
        }
        if (userService.existsByEmail(email)) {
            throw new IllegalArgumentException("El correo electrónico ya está registrado: " + email);
        }

        // Creación y persistencia segura del usuario
        User createdUser = userService.createUser(username, email, password, role);
        if (fullName != null && !fullName.isBlank()) {
            createdUser.setFullName(fullName.trim());
            userService.updateUser(createdUser);
        }

        // Envío asíncrono de credenciales por correo electrónico
        emailService.sendWelcomeCredentials(
                createdUser.getEmail(),
                createdUser.getFullName() != null ? createdUser.getFullName() : createdUser.getUsername(),
                createdUser.getUsername(),
                password,
                role);

        return createdUser;
    }

    /**
     * Autentica credenciales y emite el token JWT si la contraseña y el 2FA son
     * válidos.
     */
    public String login(String loginIdentifier, String password, String mfaCode) {
        User user = userService.findByUsername(loginIdentifier)
                .orElseGet(() -> userService.findByEmail(loginIdentifier).orElse(null));

        // Si el usuario no existe o la contraseña no coincide, penalizamos con retardo
        // antes de rechazar
        if (user == null || !userService.matchesPassword(password, user.getPassword())) {
            applyProgressiveDelay();
            throw new BadCredentialsException("Nombre de usuario, correo o contraseña incorrectos.");
        }

        if (!user.getEnabled()) {
            throw new BadCredentialsException("La cuenta se encuentra desactivada.");
        }

        // --- 🛡️ VALIDACIÓN DE 2FA ---
        if (user.getMfaEnabled()) {
            if (mfaCode == null || mfaCode.isBlank()) {
                throw new RuntimeException("MFA_REQUIRED"); // Detiene el login y exige el código
            }
            if (!mfaService.verifyCode(user.getMfaSecret(), mfaCode)) {
                applyProgressiveDelay();
                throw new BadCredentialsException("El código de 6 dígitos es incorrecto o expiró.");
            }
        }

        return jwtService.generateToken(new org.springframework.security.core.userdetails.User(
                user.getUsername(), user.getPassword(), user.getEnabled(),
                true, true, true,
                user.getRoles().stream()
                        .map(role -> new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                role.getName()))
                        .collect(Collectors.toList())),
                user.getTokenVersion());
    }

    /**
     * Procesa la solicitud de "¿Olvidaste tu contraseña?" enviando una clave
     * temporal por correo sin revelar si el usuario existe o no.
     */
    public void recoverPassword(String identifier) {
        var resultOpt = userService.resetPasswordByIdentifier(identifier);
        if (resultOpt.isEmpty()) {
            applyProgressiveDelay();
            return;
        }
        User user = resultOpt.get().getKey();
        String tempPassword = resultOpt.get().getValue();
        emailService.sendPasswordResetEmail(
                user.getEmail(),
                user.getFullName() != null ? user.getFullName() : user.getUsername(),
                user.getUsername(),
                tempPassword);
    }

    /**
     * Introduce un retardo deliberado de 1 segundo para ralentizar ataques
     * automatizados de fuerza bruta.
     */
    private void applyProgressiveDelay() {
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}