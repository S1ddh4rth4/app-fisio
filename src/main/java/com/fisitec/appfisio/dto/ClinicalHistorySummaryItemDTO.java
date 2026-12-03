package com.fisitec.appfisio.dto;

import java.time.LocalDateTime;

/**
 * Resumen ligero de una historia/evaluación clínica para listados rápidos
 * sin transferir el CLOB completo de formDataJson.
 */
public record ClinicalHistorySummaryItemDTO(
        String id,
        String recordNumber,
        String evaluationType,
        String mainDiagnosis,
        Integer painLevel,
        String physiotherapistName,
        LocalDateTime createdAt) {
}