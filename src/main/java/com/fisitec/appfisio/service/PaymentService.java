package com.fisitec.appfisio.service;

import com.fisitec.appfisio.dto.AppointmentPaymentUpdateDTO;
import com.fisitec.appfisio.dto.AppointmentResponseDTO;
import com.fisitec.appfisio.dto.PatientPackageRequestDTO;
import com.fisitec.appfisio.dto.PatientPackageResponseDTO;
import com.fisitec.appfisio.entity.Appointment;
import com.fisitec.appfisio.entity.PatientPackage;
import com.fisitec.appfisio.entity.User;
import com.fisitec.appfisio.repository.AppointmentRepository;
import com.fisitec.appfisio.repository.PatientPackageRepository;
import com.fisitec.appfisio.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PatientPackageRepository packageRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;

    @Transactional
    public PatientPackageResponseDTO buyPackage(PatientPackageRequestDTO request) {
        return buyPackage(request, null);
    }

    /**
     * Vender / Registrar compra de un paquete para un paciente validando cartera.
     */
    @Transactional
    public PatientPackageResponseDTO buyPackage(PatientPackageRequestDTO request, Authentication authentication) {
        User patient = userRepository.findById(request.getPatientIdentifier())
                .or(() -> userRepository.findByUsername(request.getPatientIdentifier()))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Paciente no encontrado: " + request.getPatientIdentifier()));

        validatePatientAccess(patient, authentication, false);

        PatientPackage patientPackage = PatientPackage.builder()
                .patient(patient)
                .packageName(request.getPackageName())
                .totalSessions(request.getTotalSessions())
                .usedSessions(0)
                .totalPrice(request.getTotalPrice())
                .paymentMethod(request.getPaymentMethod())
                .status("ACTIVO")
                .build();

        PatientPackage saved = packageRepository.save(patientPackage);
        return mapToPackageDTO(saved);
    }

    @Transactional(readOnly = true)
    public List<PatientPackageResponseDTO> getPackagesByPatient(String patientIdentifier) {
        return getPackagesByPatient(patientIdentifier, null);
    }

    /**
     * Obtener todos los paquetes de un paciente validando privacidad e identidad.
     */
    @Transactional(readOnly = true)
    public List<PatientPackageResponseDTO> getPackagesByPatient(String patientIdentifier,
            Authentication authentication) {
        User patient = userRepository.findById(patientIdentifier)
                .or(() -> userRepository.findByUsername(patientIdentifier))
                .orElseThrow(() -> new IllegalArgumentException("Paciente no encontrado"));

        validatePatientAccess(patient, authentication, true);

        return packageRepository.findByPatientIdOrderByCreatedAtDesc(patient.getId()).stream()
                .map(this::mapToPackageDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public AppointmentResponseDTO updateAppointmentPayment(Long appointmentId, AppointmentPaymentUpdateDTO updateDTO) {
        return updateAppointmentPayment(appointmentId, updateDTO, null);
    }

    /**
     * Actualizar estado de pago de una cita (Individual, Cortesía o Descuento de
     * Paquete).
     */
    @Transactional
    public AppointmentResponseDTO updateAppointmentPayment(Long appointmentId, AppointmentPaymentUpdateDTO updateDTO,
            Authentication authentication) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new IllegalArgumentException("Cita no encontrada con ID: " + appointmentId));

        validateAppointmentOwnership(appointment, authentication);

        if ("PAGADO".equalsIgnoreCase(appointment.getPaymentStatus())) {
            throw new IllegalStateException("Esta cita ya se encuentra registrada como pagada.");
        }

        String requestedStatus = updateDTO.getPaymentStatus() != null
                ? updateDTO.getPaymentStatus().trim().toUpperCase()
                : "";

        if (!"PAQUETE".equals(requestedStatus)
                && !"PAGADO".equals(requestedStatus)
                && !"CORTESIA".equals(requestedStatus)) {
            throw new IllegalArgumentException("Estado de pago no permitido: " + updateDTO.getPaymentStatus());
        }

        appointment.setPaymentMethod(updateDTO.getPaymentMethod());

        if ("PAQUETE".equals(requestedStatus)) {
            if (updateDTO.getPatientPackageId() == null || updateDTO.getPatientPackageId().isBlank()) {
                throw new IllegalArgumentException(
                        "Debe seleccionar un paquete válido para aplicar el descuento de sesión.");
            }

            PatientPackage pkg = packageRepository.findById(updateDTO.getPatientPackageId())
                    .orElseThrow(() -> new IllegalArgumentException("Paquete no encontrado"));

            if (pkg.getPatient() != null && appointment.getPatient() != null
                    && !pkg.getPatient().getId().equals(appointment.getPatient().getId())) {
                throw new IllegalArgumentException("El paquete seleccionado no pertenece al paciente de esta cita.");
            }

            if (!pkg.hasAvailableSessions()) {
                throw new IllegalStateException("El paquete seleccionado no tiene sesiones disponibles.");
            }

            pkg.consumeSession();
            packageRepository.save(pkg);
            appointment.setPatientPackage(pkg);
            appointment.setPaymentAmount(BigDecimal.ZERO);
            appointment.setPaymentStatus("PAGADO");
            appointment.setStatus("COMPLETED");
        } else if ("CORTESIA".equals(requestedStatus)) {
            appointment.setPaymentAmount(BigDecimal.ZERO);
            appointment.setPaymentStatus("PAGADO");
            appointment.setStatus("COMPLETED");
        } else {
            if (updateDTO.getAmount() == null || updateDTO.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("El monto cobrado debe ser un número mayor o igual a cero.");
            }
            appointment.setPaymentAmount(updateDTO.getAmount());
            appointment.setPaymentStatus("PAGADO");
            appointment.setStatus("COMPLETED");
        }

        Appointment saved = appointmentRepository.save(appointment);
        AppointmentResponseDTO responseDTO = mapToAppointmentDTO(saved);

        try {
            if (emailService != null) {
                emailService.sendSessionSummary(saved);
            }
        } catch (Exception ex) {
            System.err.println("Error no bloqueante enviando resumen de sesión: " + ex.getMessage());
        }

        return responseDTO;
    }

    private void validateAppointmentOwnership(Appointment appt, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        boolean isAdminOrReception = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_RECEPCION".equals(a.getAuthority()));
        boolean isAssignedPhysio = appt.getProfessional() != null
                && appt.getProfessional().getUsername().equalsIgnoreCase(authentication.getName());

        if (!isAdminOrReception && !isAssignedPhysio) {
            throw new AccessDeniedException(
                    "No tienes permisos para cobrar una cita asignada a otro fisioterapeuta.");
        }
    }

    private void validatePatientAccess(User patient, Authentication authentication, boolean allowSelfPatient) {
        if (authentication == null) {
            return;
        }
        boolean isAdminOrReception = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_RECEPCION".equals(a.getAuthority()));
        if (isAdminOrReception) {
            return;
        }

        boolean isPatientRole = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_PACIENTE".equals(a.getAuthority()));
        if (isPatientRole) {
            if (!allowSelfPatient || !patient.getUsername().equalsIgnoreCase(authentication.getName())) {
                throw new AccessDeniedException("No tienes permisos para consultar paquetes de otro paciente.");
            }
            return;
        }

        User physio = userRepository.findByUsername(authentication.getName()).orElse(null);
        boolean isPrimaryPhysio = patient.getPrimaryPhysio() != null
                && patient.getPrimaryPhysio().getUsername().equalsIgnoreCase(authentication.getName());
        boolean hasAppointments = physio != null
                && appointmentRepository.findDistinctProfessionalIdsByPatientId(patient.getId())
                        .contains(physio.getId());

        if (!isPrimaryPhysio && !hasAppointments) {
            throw new AccessDeniedException(
                    "No tienes permisos para gestionar paquetes de un paciente asignado a otro fisioterapeuta.");
        }
    }

    private PatientPackageResponseDTO mapToPackageDTO(PatientPackage p) {
        int remaining = Math.max(0, p.getTotalSessions() - p.getUsedSessions());
        return PatientPackageResponseDTO.builder()
                .id(p.getId())
                .patientId(p.getPatient().getId())
                .patientUsername(p.getPatient().getUsername())
                .packageName(p.getPackageName())
                .totalSessions(p.getTotalSessions())
                .usedSessions(p.getUsedSessions())
                .remainingSessions(remaining)
                .totalPrice(p.getTotalPrice())
                .paymentMethod(p.getPaymentMethod())
                .status(p.getStatus())
                .createdAt(p.getCreatedAt())
                .build();
    }

    private String formatDisplayName(User user) {
        if (user == null)
            return "";
        return (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName() + " (@" + user.getUsername() + ")"
                : user.getUsername();
    }

    private AppointmentResponseDTO mapToAppointmentDTO(Appointment a) {
        return AppointmentResponseDTO.builder()
                .id(a.getId())
                .patientId(a.getPatient().getId())
                .patientName(formatDisplayName(a.getPatient()))
                .professionalId(a.getProfessional().getId())
                .professionalName(formatDisplayName(a.getProfessional()))
                .appointmentDate(a.getAppointmentDate())
                .reason(a.getReason())
                .status(a.getStatus())
                .appointmentType(a.getAppointmentType())
                .clinicalNotes(a.getClinicalNotes())
                .treatmentName(a.getTreatment() != null ? a.getTreatment().getName() : null)
                .paymentStatus(a.getPaymentStatus())
                .paymentAmount(a.getPaymentAmount())
                .paymentMethod(a.getPaymentMethod())
                .packageName(a.getPatientPackage() != null ? a.getPatientPackage().getPackageName() : null)
                .build();
    }
}