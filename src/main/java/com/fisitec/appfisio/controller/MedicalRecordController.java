package com.fisitec.appfisio.controller;

import com.fisitec.appfisio.dto.MedicalRecordRequestDTO;
import com.fisitec.appfisio.dto.MedicalRecordResponseDTO;
import com.fisitec.appfisio.service.MedicalRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/medical-records")
@RequiredArgsConstructor
public class MedicalRecordController {

    private final MedicalRecordService medicalRecordService;
    private final com.fisitec.appfisio.service.AuditService auditService; // <-- INYECTADO

    /**
     * Crear una ficha médica.
     * Solo los usuarios con rol FISIOTERAPEUTA o ADMIN pueden crear expedientes.
     * Obtenemos el username del Fisioterapeuta directamente del Token JWT mediante
     * Authentication.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FISIOTERAPEUTA')")
    public ResponseEntity<MedicalRecordResponseDTO> createMedicalRecord(
            @Valid @RequestBody MedicalRecordRequestDTO request,
            Authentication authentication) {

        String currentUsername = authentication.getName();
        MedicalRecordResponseDTO response = medicalRecordService.createMedicalRecord(request, currentUsername,
                authentication);

        // Auditoría: Registrar quién escribió la nota clínica
        auditService.logAction(
                currentUsername,
                "CREATE_MEDICAL_RECORD",
                request.getPatientId(),
                "Agregó una nueva nota de evolución al expediente.");

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    /**
     * Consultar las notas de evolución de un paciente con aislamiento de cartera e
     * identidad.
     */
    @GetMapping("/patient/{patientId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FISIOTERAPEUTA', 'PACIENTE')")
    public ResponseEntity<List<MedicalRecordResponseDTO>> getPatientMedicalRecords(
            @PathVariable String patientId,
            Authentication authentication) {

        List<MedicalRecordResponseDTO> records = medicalRecordService.getPatientMedicalRecords(patientId,
                authentication);

        // Auditoría clínica obligatoria tras validar permisos
        auditService.logAction(
                authentication.getName(),
                "READ_MEDICAL_RECORD",
                patientId,
                "Consultó el historial clínico de evolución.");

        return ResponseEntity.ok(records);
    }
}