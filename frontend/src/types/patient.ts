import type { AppointmentResponseDTO } from './appointment';
import type { MedicalRecordResponseDTO } from './medicalRecord';
import type { PatientPackageResponseDTO } from './payment';
import type { PrescriptionResponseDTO } from './prescription';

export interface PatientDTO {
    id: string;
    username: string;
    email: string;
    fullName?: string;
    phone?: string;
    avatarUrl?: string;
    mfaEnabled?: boolean;
    temporaryPassword?: string;
    primaryPhysioId?: string;
    primaryPhysioUsername?: string;
    primaryPhysioName?: string;
    roles: string[];
    enabled: boolean;
    createdAt: string;
    updatedAt: string;
}

export interface CreatePatientRequest {
    username: string;
    email: string;
    password?: string;
}

export interface PatientMedicalAlertRequestDTO {
    allergies?: string | null;
    pathologicalHistory?: string | null;
    currentMedications?: string | null;
}

export interface PatientMedicalAlertResponseDTO {
    patientId: string;
    allergies: string | null;
    pathologicalHistory: string | null;
    currentMedications: string | null;
    updatedBy: string | null;
    updatedAt: string | null;
}

export interface ClinicalHistorySummaryItemDTO {
    id: string;
    recordNumber: string;
    evaluationType: string;
    mainDiagnosis: string | null;
    painLevel: number | null;
    physiotherapistName: string;
    createdAt: string;
}

export interface PatientSummaryDTO {
    patient: PatientDTO;
    recordNumber: string;
    medicalAlerts: PatientMedicalAlertResponseDTO;
    clinicalHistories: ClinicalHistorySummaryItemDTO[];
    recentMedicalRecords: MedicalRecordResponseDTO[];
    recentAppointments: AppointmentResponseDTO[];
    activePackages: PatientPackageResponseDTO[];
    activePrescriptions: PrescriptionResponseDTO[];
}