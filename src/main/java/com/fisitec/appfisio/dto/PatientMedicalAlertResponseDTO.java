package com.fisitec.appfisio.dto;

import java.time.LocalDateTime;

/**
 * Contrato de salida con las alertas médicas del paciente descifradas para
 * lectura autorizada.
 */
public record PatientMedicalAlertResponseDTO(
        String patientId,
        String allergies,
        String pathologicalHistory,
        String currentMedications,
        String updatedBy,
        LocalDateTime updatedAt) {
}