package com.fisitec.appfisio.service;

import com.fisitec.appfisio.dto.PatientMedicalAlertRequestDTO;
import com.fisitec.appfisio.dto.PatientMedicalAlertResponseDTO;
import com.fisitec.appfisio.dto.PatientSummaryDTO;
import com.fisitec.appfisio.dto.UserDTO;
import com.fisitec.appfisio.entity.PatientMedicalAlert;
import com.fisitec.appfisio.entity.Role;
import com.fisitec.appfisio.entity.User;
import com.fisitec.appfisio.repository.AppointmentRepository;
import com.fisitec.appfisio.repository.ClinicalHistoryRepository;
import com.fisitec.appfisio.repository.PatientMedicalAlertRepository;
import com.fisitec.appfisio.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientSummaryServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PatientMedicalAlertRepository medicalAlertRepository;

    @Mock
    private ClinicalHistoryRepository clinicalHistoryRepository;

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private UserService userService;

    @Mock
    private MedicalRecordService medicalRecordService;

    @Mock
    private AppointmentService appointmentService;

    @Mock
    private PaymentService paymentService;

    @Mock
    private ExercisePrescriptionService prescriptionService;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private PatientSummaryService patientSummaryService;

    private User patient;
    private User primaryPhysio;
    private User otherPhysio;
    private Authentication primaryPhysioAuth;
    private Authentication otherPhysioAuth;

    @BeforeEach
    void setUp() {
        Role patientRole = new Role();
        patientRole.setName("ROLE_PACIENTE");

        Role physioRole = new Role();
        physioRole.setName("ROLE_FISIOTERAPEUTA");

        primaryPhysio = new User();
        primaryPhysio.setId("physio-uuid-1");
        primaryPhysio.setUsername("fisio1");
        primaryPhysio.setFullName("Dra. Ana Gómez");
        primaryPhysio.setRoles(Set.of(physioRole));

        otherPhysio = new User();
        otherPhysio.setId("physio-uuid-2");
        otherPhysio.setUsername("fisio2");
        otherPhysio.setRoles(Set.of(physioRole));

        patient = new User();
        patient.setId("patient-uuid-1");
        patient.setUsername("paciente1");
        patient.setFullName("Carlos Pérez");
        patient.setRoles(Set.of(patientRole));
        patient.setPrimaryPhysio(primaryPhysio);

        primaryPhysioAuth = new UsernamePasswordAuthenticationToken(
                "fisio1", null, List.of(new SimpleGrantedAuthority("ROLE_FISIOTERAPEUTA")));

        otherPhysioAuth = new UsernamePasswordAuthenticationToken(
                "fisio2", null, List.of(new SimpleGrantedAuthority("ROLE_FISIOTERAPEUTA")));
    }

    @Test
    @DisplayName("Debe devolver un Resumen 360° limpio y sin errores cuando el paciente es nuevo")
    void shouldReturnCleanSummaryForNewPatientWithoutRecords() {
        UserDTO patientDto = new UserDTO();
        patientDto.setId("patient-uuid-1");
        patientDto.setUsername("paciente1");

        when(userRepository.findById("patient-uuid-1")).thenReturn(Optional.of(patient));
        when(userRepository.findByUsername("fisio1")).thenReturn(Optional.of(primaryPhysio));
        when(medicalAlertRepository.findByPatientId("patient-uuid-1")).thenReturn(Optional.empty());
        when(clinicalHistoryRepository.findByPatientIdOrderByCreatedAtDesc("patient-uuid-1")).thenReturn(List.of());
        when(medicalRecordService.getPatientMedicalRecords("patient-uuid-1", primaryPhysioAuth)).thenReturn(List.of());
        when(appointmentService.getAppointmentsByPatient("patient-uuid-1", primaryPhysioAuth)).thenReturn(List.of());
        when(paymentService.getPackagesByPatient("patient-uuid-1", primaryPhysioAuth)).thenReturn(List.of());
        when(prescriptionService.getPatientPrescriptions("patient-uuid-1", primaryPhysioAuth)).thenReturn(List.of());
        when(userService.convertToDTO(patient)).thenReturn(patientDto);

        PatientSummaryDTO summary = patientSummaryService.getPatientSummary("patient-uuid-1", primaryPhysioAuth);

        assertNotNull(summary);
        assertEquals("EXP-PACIENTE1", summary.recordNumber());
        assertNotNull(summary.medicalAlerts());
        assertNull(summary.medicalAlerts().allergies());
        assertTrue(summary.clinicalHistories().isEmpty());
        assertTrue(summary.recentMedicalRecords().isEmpty());
        assertTrue(summary.recentAppointments().isEmpty());
        assertTrue(summary.activePackages().isEmpty());
        assertTrue(summary.activePrescriptions().isEmpty());

        verify(auditService).logAction(
                eq("fisio1"),
                eq("READ_PATIENT_SUMMARY"),
                eq("patient-uuid-1"),
                any(String.class));
    }

    @Test
    @DisplayName("Debe bloquear con AccessDeniedException a un fisioterapeuta ajeno a la cartera del paciente")
    void shouldBlockOtherPhysiotherapistOutsidePortfolio() {
        when(userRepository.findById("patient-uuid-1")).thenReturn(Optional.of(patient));
        when(userRepository.findByUsername("fisio2")).thenReturn(Optional.of(otherPhysio));
        when(appointmentRepository.findDistinctProfessionalIdsByPatientId("patient-uuid-1")).thenReturn(List.of());

        assertThrows(AccessDeniedException.class,
                () -> patientSummaryService.getPatientSummary("patient-uuid-1", otherPhysioAuth));
    }

    @Test
    @DisplayName("Debe guardar alertas médicas normalizando espacios y convirtiendo textos vacíos en null")
    void shouldUpsertMedicalAlertsAndNormalizeBlankFields() {
        PatientMedicalAlertRequestDTO request = new PatientMedicalAlertRequestDTO(
                "  Penicilina y látex  ",
                "Hipertensión controlada",
                "   ");

        when(userRepository.findById("patient-uuid-1")).thenReturn(Optional.of(patient));
        when(userRepository.findByUsername("fisio1")).thenReturn(Optional.of(primaryPhysio));
        when(medicalAlertRepository.findByPatientId("patient-uuid-1")).thenReturn(Optional.empty());
        when(medicalAlertRepository.saveAndFlush(any(PatientMedicalAlert.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PatientMedicalAlertResponseDTO response = patientSummaryService.upsertMedicalAlerts(
                "patient-uuid-1", request, primaryPhysioAuth);

        ArgumentCaptor<PatientMedicalAlert> captor = ArgumentCaptor.forClass(PatientMedicalAlert.class);
        verify(medicalAlertRepository).saveAndFlush(captor.capture());

        PatientMedicalAlert captured = captor.getValue();
        assertEquals("Penicilina y látex", captured.getAllergies());
        assertEquals("Hipertensión controlada", captured.getPathologicalHistory());
        assertNull(captured.getCurrentMedications());

        assertEquals("Penicilina y látex", response.allergies());
        assertNull(response.currentMedications());

        verify(auditService).logAction(
                eq("fisio1"),
                eq("UPDATE_MEDICAL_ALERTS"),
                eq("patient-uuid-1"),
                any(String.class));
    }
}