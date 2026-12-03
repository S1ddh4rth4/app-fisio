package com.fisitec.appfisio.dto;

import jakarta.validation.constraints.Size;

/**
 * Contrato de entrada para registrar o actualizar las alertas médicas rápidas
 * de un paciente.
 */
public record PatientMedicalAlertRequestDTO(
        @Size(max = 2000, message = "El campo de alergias no puede superar los 2000 caracteres") String allergies,

        @Size(max = 3000, message = "Los antecedentes patológicos no pueden superar los 3000 caracteres") String pathologicalHistory,

        @Size(max = 2000, message = "Los medicamentos actuales no pueden superar los 2000 caracteres") String currentMedications) {
}