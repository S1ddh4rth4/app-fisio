package com.fisitec.appfisio.config;

import com.fisitec.appfisio.entity.Role;
import com.fisitec.appfisio.repository.RoleRepository;
import com.fisitec.appfisio.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Data initializer to seed default roles (always) and demo users (dev only).
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserService userService;
    private final Environment environment;

    @Override
    public void run(String... args) {
        // 1. Roles del sistema (siempre requeridos)
        createRoleIfNotExists("ROLE_ADMIN");
        createRoleIfNotExists("ROLE_FISIOTERAPEUTA");
        createRoleIfNotExists("ROLE_RECEPCION");
        createRoleIfNotExists("ROLE_PACIENTE");

        boolean isDev = Arrays.asList(environment.getActiveProfiles()).contains("dev");
        if (!isDev) {
            return;
        }

        // 2. Usuarios demo únicamente en desarrollo local (dev)
        if (!userService.existsByUsername("admin")) {
            userService.createUser("admin", "admin@appfisio.com", "admin123", "ROLE_ADMIN");
        }

        if (!userService.existsByUsername("fisio1")) {
            userService.createUser("fisio1", "fisio1@appfisio.com", "fisio123", "ROLE_FISIOTERAPEUTA");
        }

        if (!userService.existsByUsername("paciente1")) {
            var patient = userService.createUser("paciente1", "paciente1@appfisio.com", "paciente123", "ROLE_PACIENTE");
            userService.findByUsername("fisio1").ifPresent(fisio -> {
                patient.setPrimaryPhysio(fisio);
                userService.updateUser(patient);
            });
        } else {
            userService.findByUsername("paciente1").ifPresent(patient -> {
                if (patient.getPrimaryPhysio() == null) {
                    userService.findByUsername("fisio1").ifPresent(fisio -> {
                        patient.setPrimaryPhysio(fisio);
                        userService.updateUser(patient);
                    });
                }
            });
        }
    }

    private void createRoleIfNotExists(String roleName) {
        if (roleRepository.findByName(roleName).isEmpty()) {
            Role role = new Role();
            role.setName(roleName);
            roleRepository.save(role);
        }
    }
}