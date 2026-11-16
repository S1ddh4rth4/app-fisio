package com.fisitec.appfisio.service;

import com.fisitec.appfisio.dto.MedicalRecordRequestDTO;
import com.fisitec.appfisio.dto.MedicalRecordResponseDTO;
import com.fisitec.appfisio.entity.Appointment;
import com.fisitec.appfisio.entity.MedicalRecord;
import com.fisitec.appfisio.entity.User;
import com.fisitec.appfisio.repository.AppointmentRepository;
import com.fisitec.appfisio.repository.MedicalRecordRepository;
import com.fisitec.appfisio.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MedicalRecordService {

        private final MedicalRecordRepository medicalRecordRepository;
        private final UserRepository userRepository;
        private final AppointmentRepository appointmentRepository;

        @Transactional
        public MedicalRecordResponseDTO createMedicalRecord(MedicalRecordRequestDTO request,
                        String physiotherapistUsername) {
                return createMedicalRecord(request, physiotherapistUsername, null);
        }

        @Transactional
        public MedicalRecordResponseDTO createMedicalRecord(MedicalRecordRequestDTO request,
                        String physiotherapistUsername,
                        Authentication authentication) {
                // 1. Buscar al Paciente por UUID o por username
                User patient = findUserByIdOrUsername(request.getPatientId());

                // 2. Buscar al Fisioterapeuta (quien está ejecutando la acción) por su username
                User physiotherapist = userRepository.findByUsername(physiotherapistUsername)
                                .orElseThrow(() -> new IllegalArgumentException("Fisioterapeuta no encontrado"));

                validateRecordAccess(patient, authentication, false);

                // 3. Buscar la Cita si se proporcionó un ID
                Appointment appointment = null;
                if (request.getAppointmentId() != null) {
                        appointment = appointmentRepository.findById(request.getAppointmentId())
                                        .orElseThrow(
                                                        () -> new IllegalArgumentException(
                                                                        "Cita no encontrada con ID: "
                                                                                        + request.getAppointmentId()));
                }

                // 4. Construir la entidad MedicalRecord
                MedicalRecord record = MedicalRecord.builder()
                                .patient(patient)
                                .physiotherapist(physiotherapist)
                                .appointment(appointment)
                                .diagnosis(request.getDiagnosis())
                                .notes(request.getNotes())
                                .build();

                // saveAndFlush obliga a la base de datos a generar y devolver la fecha
                // inmediatamente
                MedicalRecord savedRecord = medicalRecordRepository.saveAndFlush(record);
                return mapToDTO(savedRecord);
        }

        @Transactional(readOnly = true)
        public List<MedicalRecordResponseDTO> getPatientMedicalRecords(String patientIdentifier) {
                return getPatientMedicalRecords(patientIdentifier, null);
        }

        @Transactional(readOnly = true)
        public List<MedicalRecordResponseDTO> getPatientMedicalRecords(String patientIdentifier,
                        Authentication authentication) {
                // Buscar paciente por UUID o por Username
                User patient = findUserByIdOrUsername(patientIdentifier);

                validateRecordAccess(patient, authentication, true);

                return medicalRecordRepository.findByPatientIdOrderByCreatedAtDesc(patient.getId())
                                .stream()
                                .map(this::mapToDTO)
                                .collect(Collectors.toList());
        }

        private void validateRecordAccess(User patient, Authentication authentication, boolean allowSelfPatient) {
                if (authentication == null) {
                        return;
                }
                boolean isAdmin = authentication.getAuthorities().stream()
                                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
                if (isAdmin) {
                        return;
                }
                boolean isPatientRole = authentication.getAuthorities().stream()
                                .anyMatch(a -> "ROLE_PACIENTE".equals(a.getAuthority()));
                if (isPatientRole) {
                        if (!allowSelfPatient || !patient.getUsername().equalsIgnoreCase(authentication.getName())) {
                                throw new AccessDeniedException(
                                                "No tienes permisos para consultar notas clínicas de otro paciente.");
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
                                        "No tienes permisos para consultar o redactar notas de un paciente asignado a otro fisioterapeuta.");
                }
        }

        private User findUserByIdOrUsername(String identifier) {
                return userRepository.findById(identifier)
                                .or(() -> userRepository.findByUsername(identifier))
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Paciente no encontrado: " + identifier));
        }

        // Método auxiliar para mapear Entidad -> ResponseDTO
        private MedicalRecordResponseDTO mapToDTO(MedicalRecord record) {
                String patientDisplay = (record.getPatient().getFullName() != null
                                && !record.getPatient().getFullName().isBlank())
                                                ? record.getPatient().getFullName() + " (@"
                                                                + record.getPatient().getUsername() + ")"
                                                : record.getPatient().getUsername();
                String physioDisplay = (record.getPhysiotherapist().getFullName() != null
                                && !record.getPhysiotherapist().getFullName().isBlank())
                                                ? record.getPhysiotherapist().getFullName() + " (@"
                                                                + record.getPhysiotherapist().getUsername() + ")"
                                                : record.getPhysiotherapist().getUsername();

                return MedicalRecordResponseDTO.builder()
                                .id(record.getId())
                                .patientId(record.getPatient().getId())
                                .patientName(patientDisplay)
                                .physiotherapistId(record.getPhysiotherapist().getId())
                                .physiotherapistName(physioDisplay)
                                .appointmentId(record.getAppointment() != null ? record.getAppointment().getId() : null)
                                .diagnosis(record.getDiagnosis())
                                .notes(record.getNotes())
                                .createdAt(record.getCreatedAt())
                                .build();
        }
}