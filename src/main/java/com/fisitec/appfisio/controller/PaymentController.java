package com.fisitec.appfisio.controller;

import com.fisitec.appfisio.dto.AppointmentPaymentUpdateDTO;
import com.fisitec.appfisio.dto.AppointmentResponseDTO;
import com.fisitec.appfisio.dto.PatientPackageRequestDTO;
import com.fisitec.appfisio.dto.PatientPackageResponseDTO;
import com.fisitec.appfisio.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * Vender / Registrar compra de un paquete de sesiones (Admin, Recepción o Fisio
     * asignado).
     */
    @PostMapping("/packages")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION', 'FISIOTERAPEUTA')")
    public ResponseEntity<PatientPackageResponseDTO> buyPackage(
            @Valid @RequestBody PatientPackageRequestDTO request,
            Authentication authentication) {
        PatientPackageResponseDTO response = paymentService.buyPackage(request, authentication);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    /**
     * Obtener paquetes de un paciente (Admin, Recepción, Fisio asignado o el
     * Paciente propio).
     */
    @GetMapping("/packages/patient/{patientId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION', 'FISIOTERAPEUTA', 'PACIENTE')")
    public ResponseEntity<List<PatientPackageResponseDTO>> getPatientPackages(
            @PathVariable String patientId,
            Authentication authentication) {
        return ResponseEntity.ok(paymentService.getPackagesByPatient(patientId, authentication));
    }

    /**
     * Actualizar estado de pago de una cita (Pagar consulta o descontar de
     * paquete).
     */
    @PutMapping("/appointments/{appointmentId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCION', 'FISIOTERAPEUTA')")
    public ResponseEntity<AppointmentResponseDTO> updateAppointmentPayment(
            @PathVariable Long appointmentId,
            @Valid @RequestBody AppointmentPaymentUpdateDTO updateDTO,
            Authentication authentication) {
        return ResponseEntity.ok(paymentService.updateAppointmentPayment(appointmentId, updateDTO, authentication));
    }
}