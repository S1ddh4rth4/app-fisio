package com.fisitec.appfisio.dto;

import java.util.List;

/**
 * Contrato de salida agregador para la vista Resumen 360° del expediente del
 * paciente.
 */
public record PatientSummaryDTO(
        UserDTO patient,
        String recordNumber,
        PatientMedicalAlertResponseDTO medicalAlerts,
        List<ClinicalHistorySummaryItemDTO> clinicalHistories,
        List<MedicalRecordResponseDTO> recentMedicalRecords,
        List<AppointmentResponseDTO> recentAppointments,
        List<PatientPackageResponseDTO> activePackages,
        List<PrescriptionResponseDTO> activePrescriptions) {
}