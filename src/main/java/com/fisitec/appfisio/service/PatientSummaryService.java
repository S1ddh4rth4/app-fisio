package com.fisitec.appfisio.service;

import com.fisitec.appfisio.dto.AppointmentResponseDTO;
import com.fisitec.appfisio.dto.ClinicalHistorySummaryItemDTO;
import com.fisitec.appfisio.dto.MedicalRecordResponseDTO;
import com.fisitec.appfisio.dto.PatientMedicalAlertRequestDTO;
import com.fisitec.appfisio.dto.PatientMedicalAlertResponseDTO;
import com.fisitec.appfisio.dto.PatientPackageResponseDTO;
import com.fisitec.appfisio.dto.PatientSummaryDTO;
import com.fisitec.appfisio.dto.PrescriptionResponseDTO;
import com.fisitec.appfisio.entity.ClinicalHistory;
import com.fisitec.appfisio.entity.PatientMedicalAlert;
import com.fisitec.appfisio.entity.User;
import com.fisitec.appfisio.repository.AppointmentRepository;
import com.fisitec.appfisio.repository.ClinicalHistoryRepository;
import com.fisitec.appfisio.repository.PatientMedicalAlertRepository;
import com.fisitec.appfisio.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Servicio agregador para el Resumen 360° del expediente clínico y gestión
 * de alertas médicas transversales del paciente.
 */
@Service
public class PatientSummaryService {

    private static final int RECENT_ITEMS_LIMIT = 5;

    private final UserRepository userRepository;
    private final PatientMedicalAlertRepository medicalAlertRepository;
    private final ClinicalHistoryRepository clinicalHistoryRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserService userService;
    private final MedicalRecordService medicalRecordService;
    private final AppointmentService appointmentService;
    private final PaymentService paymentService;
    private final ExercisePrescriptionService prescriptionService;
    private final AuditService auditService;

    public PatientSummaryService(
            UserRepository userRepository,
            PatientMedicalAlertRepository medicalAlertRepository,
            ClinicalHistoryRepository clinicalHistoryRepository,
            AppointmentRepository appointmentRepository,
            UserService userService,
            MedicalRecordService medicalRecordService,
            AppointmentService appointmentService,
            PaymentService paymentService,
            ExercisePrescriptionService prescriptionService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.medicalAlertRepository = medicalAlertRepository;
        this.clinicalHistoryRepository = clinicalHistoryRepository;
        this.appointmentRepository = appointmentRepository;
        this.userService = userService;
        this.medicalRecordService = medicalRecordService;
        this.appointmentService = appointmentService;
        this.paymentService = paymentService;
        this.prescriptionService = prescriptionService;
        this.auditService = auditService;
    }

    /**
     * Construye el resumen integral de un paciente validando aislamiento de cartera
     * e identidad.
     */
    @Transactional(readOnly = true)
    public PatientSummaryDTO getPatientSummary(String patientIdentifier, Authentication authentication) {
        User patient = findPatientOrThrow(patientIdentifier);
        validateSummaryReadAccess(patient, authentication);

        PatientMedicalAlertResponseDTO alertsDto = medicalAlertRepository.findByPatientId(patient.getId())
                .map(this::mapAlertToDTO)
                .orElseGet(() -> emptyAlertDTO(patient.getId()));

        List<ClinicalHistory> histories = clinicalHistoryRepository
                .findByPatientIdOrderByCreatedAtDesc(patient.getId());

        String recordNumber = histories.isEmpty()
                ? "EXP-" + patient.getUsername().toUpperCase()
                : histories.get(0).getRecordNumber();

        List<ClinicalHistorySummaryItemDTO> historySummaries = histories.stream()
                .map(this::mapHistoryToSummaryItem)
                .toList();

        List<MedicalRecordResponseDTO> recentRecords = medicalRecordService
                .getPatientMedicalRecords(patient.getId(), authentication).stream()
                .limit(RECENT_ITEMS_LIMIT)
                .toList();

        List<AppointmentResponseDTO> recentAppointments = appointmentService
                .getAppointmentsByPatient(patient.getId(), authentication).stream()
                .sorted(Comparator.comparing(
                        a -> a != null ? a.getAppointmentDate() : null,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(RECENT_ITEMS_LIMIT)
                .toList();

        List<PatientPackageResponseDTO> activePackages = paymentService
                .getPackagesByPatient(patient.getId(), authentication).stream()
                .filter(pkg -> "ACTIVO".equalsIgnoreCase(pkg.getStatus())
                        && pkg.getRemainingSessions() != null
                        && pkg.getRemainingSessions() > 0)
                .toList();

        List<PrescriptionResponseDTO> activePrescriptions = prescriptionService
                .getPatientPrescriptions(patient.getId(), authentication).stream()
                .filter(p -> "ACTIVA".equalsIgnoreCase(p.getStatus()))
                .toList();

        if (authentication != null) {
            auditService.logAction(
                    authentication.getName(),
                    "READ_PATIENT_SUMMARY",
                    patient.getId(),
                    "Consultó el resumen 360° del expediente clínico.");
        }

        return new PatientSummaryDTO(
                userService.convertToDTO(patient),
                recordNumber,
                alertsDto,
                historySummaries,
                recentRecords,
                recentAppointments,
                activePackages,
                activePrescriptions);
    }

    /**
     * Crea o actualiza las alertas médicas rápidas (alergias, antecedentes y
     * medicación) de un paciente.
     */
    @Transactional
    public PatientMedicalAlertResponseDTO upsertMedicalAlerts(
            String patientIdentifier,
            PatientMedicalAlertRequestDTO request,
            Authentication authentication) {
        User patient = findPatientOrThrow(patientIdentifier);
        validateAlertWriteAccess(patient, authentication);

        PatientMedicalAlert alert = medicalAlertRepository.findByPatientId(patient.getId())
                .orElseGet(() -> PatientMedicalAlert.builder()
                        .patient(patient)
                        .build());

        alert.setAllergies(normalizeText(request.allergies()));
        alert.setPathologicalHistory(normalizeText(request.pathologicalHistory()));
        alert.setCurrentMedications(normalizeText(request.currentMedications()));

        PatientMedicalAlert saved = medicalAlertRepository.saveAndFlush(alert);

        if (authentication != null) {
            auditService.logAction(
                    authentication.getName(),
                    "UPDATE_MEDICAL_ALERTS",
                    patient.getId(),
                    "Actualizó las alertas médicas rápidas (alergias/antecedentes) del expediente.");
        }

        return mapAlertToDTO(saved);
    }

    private User findPatientOrThrow(String identifier) {
        User user = userRepository.findById(identifier)
                .or(() -> userRepository.findByUsername(identifier))
                .orElseThrow(() -> new IllegalArgumentException("Paciente no encontrado: " + identifier));

        boolean isPatientRole = user.getRoles() != null && user.getRoles().stream()
                .anyMatch(role -> "ROLE_PACIENTE".equals(role.getName()));

        if (!isPatientRole) {
            throw new IllegalArgumentException("El usuario indicado no corresponde a un expediente de paciente.");
        }

        return user;
    }

    private void validateSummaryReadAccess(User patient, Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Autenticación requerida para consultar el resumen clínico.");
        }

        boolean isAdmin = hasRole(authentication, "ROLE_ADMIN");
        if (isAdmin) {
            return;
        }

        boolean isPatient = hasRole(authentication, "ROLE_PACIENTE");
        if (isPatient) {
            if (!patient.getUsername().equalsIgnoreCase(authentication.getName())) {
                throw new AccessDeniedException("No tienes permisos para consultar el resumen de otro paciente.");
            }
            return;
        }

        boolean isFisio = hasRole(authentication, "ROLE_FISIOTERAPEUTA");
        if (isFisio) {
            validatePhysioPortfolio(patient, authentication.getName());
            return;
        }

        throw new AccessDeniedException("Tu rol no cuenta con permisos para consultar el expediente clínico.");
    }

    private void validateAlertWriteAccess(User patient, Authentication authentication) {
        if (authentication == null) {
            throw new AccessDeniedException("Autenticación requerida para modificar alertas médicas.");
        }

        if (hasRole(authentication, "ROLE_ADMIN")) {
            return;
        }

        if (hasRole(authentication, "ROLE_FISIOTERAPEUTA")) {
            validatePhysioPortfolio(patient, authentication.getName());
            return;
        }

        throw new AccessDeniedException("Solo el personal clínico autorizado puede modificar alertas médicas.");
    }

    private void validatePhysioPortfolio(User patient, String physioUsername) {
        User physio = userRepository.findByUsername(physioUsername)
                .orElseThrow(() -> new AccessDeniedException("Fisioterapeuta en sesión no encontrado."));

        boolean isPrimaryPhysio = patient.getPrimaryPhysio() != null
                && patient.getPrimaryPhysio().getId().equals(physio.getId());
        boolean hasAppointments = appointmentRepository
                .findDistinctProfessionalIdsByPatientId(patient.getId())
                .contains(physio.getId());

        if (!isPrimaryPhysio && !hasAppointments) {
            throw new AccessDeniedException(
                    "No tienes permisos para acceder al expediente de un paciente asignado a otro fisioterapeuta.");
        }
    }

    private boolean hasRole(Authentication authentication, String roleName) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> roleName.equals(a.getAuthority()));
    }

    private String normalizeText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private PatientMedicalAlertResponseDTO mapAlertToDTO(PatientMedicalAlert alert) {
        return new PatientMedicalAlertResponseDTO(
                alert.getPatient().getId(),
                alert.getAllergies(),
                alert.getPathologicalHistory(),
                alert.getCurrentMedications(),
                alert.getUpdatedBy(),
                alert.getUpdatedAt());
    }

    private PatientMedicalAlertResponseDTO emptyAlertDTO(String patientId) {
        return new PatientMedicalAlertResponseDTO(patientId, null, null, null, null, null);
    }

    private ClinicalHistorySummaryItemDTO mapHistoryToSummaryItem(ClinicalHistory history) {
        User physio = history.getPhysiotherapist();
        String physioDisplay = (physio.getFullName() != null && !physio.getFullName().isBlank())
                ? physio.getFullName() + " (@" + physio.getUsername() + ")"
                : physio.getUsername();

        return new ClinicalHistorySummaryItemDTO(
                history.getId(),
                history.getRecordNumber(),
                history.getEvaluationType(),
                history.getMainDiagnosis(),
                history.getPainLevel(),
                physioDisplay,
                history.getCreatedAt());
    }
}