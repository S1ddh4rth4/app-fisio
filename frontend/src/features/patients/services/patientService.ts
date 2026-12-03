import api from '../../../api/axios';
import type {
    PatientDTO,
    PatientMedicalAlertRequestDTO,
    PatientMedicalAlertResponseDTO,
    PatientSummaryDTO,
} from '../../../types/patient';

export const patientService = {
    // Obtener listado de pacientes
    getAll: async (): Promise<PatientDTO[]> => {
        const response = await api.get<PatientDTO[]>('/v1/patients');
        return response.data;
    },

    // Registrar paciente rápido con Nombre, Correo y Fisioterapeuta opcional (si lo crea Admin/Recepción)
    create: async (data: { fullName: string; email: string; acceptsPrivacyPolicy: boolean; assignedPhysioUsername?: string }): Promise<PatientDTO> => {
        const response = await api.post<PatientDTO>('/v1/patients', data);
        return response.data;
    },

    // Reasignar fisioterapeuta de cabecera (Solo Admin)
    assignPhysio: async (patientId: string, physioUsername: string): Promise<PatientDTO> => {
        const response = await api.patch<PatientDTO>(`/v1/patients/${patientId}/assign-physio`, null, {
            params: { physioUsername },
        });
        return response.data;
    },

    // Borrado inteligente (si fue creado por error) o Derecho al Olvido
    delete: async (patientId: string): Promise<{ message: string }> => {
        const response = await api.delete<{ message: string }>(`/v1/patients/${patientId}`);
        return response.data;
    },

    // Obtener Resumen 360° del expediente del paciente
    getSummary: async (patientId: string): Promise<PatientSummaryDTO> => {
        const response = await api.get<PatientSummaryDTO>(`/v1/patients/${patientId}/summary`);
        return response.data;
    },

    // Registrar o actualizar alertas médicas rápidas (alergias, antecedentes y medicación)
    upsertMedicalAlerts: async (
        patientId: string,
        data: PatientMedicalAlertRequestDTO
    ): Promise<PatientMedicalAlertResponseDTO> => {
        const response = await api.put<PatientMedicalAlertResponseDTO>(
            `/v1/patients/${patientId}/medical-alerts`,
            data
        );
        return response.data;
    },
};