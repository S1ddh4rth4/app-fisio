import { useState, useEffect, type FormEvent } from 'react';
import { X, AlertCircle, ShieldCheck, Activity, Stethoscope } from 'lucide-react';
import { Button } from '../../../components/ui/Button';
import { patientService } from '../../patients/services/patientService';
import type { PatientMedicalAlertResponseDTO } from '../../../types/patient';

interface MedicalAlertsModalProps {
    isOpen: boolean;
    onClose: () => void;
    patientId: string;
    patientDisplayName: string;
    initialAlerts: PatientMedicalAlertResponseDTO | null;
    onSaved: (updated: PatientMedicalAlertResponseDTO) => void;
}

export const MedicalAlertsModal = ({
    isOpen,
    onClose,
    patientId,
    patientDisplayName,
    initialAlerts,
    onSaved,
}: MedicalAlertsModalProps) => {
    const [allergies, setAllergies] = useState('');
    const [pathologicalHistory, setPathologicalHistory] = useState('');
    const [currentMedications, setCurrentMedications] = useState('');
    const [isSaving, setIsSaving] = useState(false);
    const [errorMsg, setErrorMsg] = useState<string | null>(null);

    useEffect(() => {
        if (isOpen) {
            setAllergies(initialAlerts?.allergies || '');
            setPathologicalHistory(initialAlerts?.pathologicalHistory || '');
            setCurrentMedications(initialAlerts?.currentMedications || '');
            setErrorMsg(null);
        }
    }, [isOpen, initialAlerts]);

    if (!isOpen) return null;

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setErrorMsg(null);
        setIsSaving(true);

        try {
            const updated = await patientService.upsertMedicalAlerts(patientId, {
                allergies,
                pathologicalHistory,
                currentMedications,
            });
            onSaved(updated);
            onClose();
        } catch (err: any) {
            setErrorMsg(
                err.response?.data?.message || 'No se pudieron guardar las alertas médicas.'
            );
        } finally {
            setIsSaving(false);
        }
    };

    return (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs">
            <div className="bg-white rounded-3xl max-w-xl w-full p-6 sm:p-8 shadow-xl border border-slate-200 animate-in fade-in zoom-in-95 duration-200 max-h-[90vh] overflow-y-auto">
                <div className="flex items-center justify-between pb-4 border-b border-slate-100">
                    <div>
                        <h2 className="text-xl font-bold text-slate-900">Alertas Médicas & Antecedentes</h2>
                        <p className="text-xs text-slate-500 mt-0.5">
                            Paciente: <strong className="text-slate-700">{patientDisplayName}</strong> • Cifrado AES-GCM
                        </p>
                    </div>
                    <button
                        type="button"
                        onClick={onClose}
                        className="p-2 text-slate-400 hover:text-slate-700 hover:bg-slate-100 rounded-full transition cursor-pointer"
                    >
                        <X className="w-5 h-5" />
                    </button>
                </div>

                {errorMsg && (
                    <div className="my-4 p-3.5 bg-rose-50 border border-rose-200 rounded-2xl flex items-start gap-2.5 text-sm text-rose-800">
                        <AlertCircle className="w-5 h-5 text-rose-600 shrink-0 mt-0.5" />
                        <span>{errorMsg}</span>
                    </div>
                )}

                <form onSubmit={handleSubmit} className="space-y-4 mt-4">
                    <div>
                        <label className="flex items-center gap-1.5 text-sm font-semibold text-slate-800 mb-1.5">
                            <AlertCircle className="w-4 h-4 text-rose-500" />
                            Alergias Conocidas
                        </label>
                        <textarea
                            rows={2}
                            maxLength={2000}
                            placeholder="Ej. Alergia a penicilina, AINEs, látex, gel conductor... (Dejar vacío si no refiere)"
                            value={allergies}
                            onChange={(e) => setAllergies(e.target.value)}
                            className="w-full bg-white text-slate-900 placeholder:text-slate-400 text-sm rounded-xl border border-slate-300 hover:border-slate-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500/20 focus-visible:border-teal-600 px-4 py-3 transition-all duration-200"
                        />
                    </div>

                    <div>
                        <label className="flex items-center gap-1.5 text-sm font-semibold text-slate-800 mb-1.5">
                            <Activity className="w-4 h-4 text-amber-600" />
                            Antecedentes Patológicos / Quirúrgicos Relevantes
                        </label>
                        <textarea
                            rows={3}
                            maxLength={3000}
                            placeholder="Ej. Diabetes tipo 2, hipertensión arterial, cirugía de ligamento cruzado (2024), marcapasos..."
                            value={pathologicalHistory}
                            onChange={(e) => setPathologicalHistory(e.target.value)}
                            className="w-full bg-white text-slate-900 placeholder:text-slate-400 text-sm rounded-xl border border-slate-300 hover:border-slate-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500/20 focus-visible:border-teal-600 px-4 py-3 transition-all duration-200"
                        />
                    </div>

                    <div>
                        <label className="flex items-center gap-1.5 text-sm font-semibold text-slate-800 mb-1.5">
                            <Stethoscope className="w-4 h-4 text-teal-600" />
                            Medicación Actual
                        </label>
                        <textarea
                            rows={2}
                            maxLength={2000}
                            placeholder="Ej. Metformina 850 mg c/12h, Losartán 50 mg..."
                            value={currentMedications}
                            onChange={(e) => setCurrentMedications(e.target.value)}
                            className="w-full bg-white text-slate-900 placeholder:text-slate-400 text-sm rounded-xl border border-slate-300 hover:border-slate-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500/20 focus-visible:border-teal-600 px-4 py-3 transition-all duration-200"
                        />
                    </div>

                    <div className="flex items-center justify-between pt-4 border-t border-slate-100">
                        <span className="inline-flex items-center gap-1 text-xs text-slate-500">
                            <ShieldCheck className="w-4 h-4 text-teal-600" />
                            Visible en el Resumen 360°
                        </span>
                        <div className="flex items-center gap-3">
                            <Button type="button" variant="outline" size="md" onClick={onClose}>
                                Cancelar
                            </Button>
                            <Button type="submit" variant="primary" size="md" isLoading={isSaving}>
                                Guardar Alertas
                            </Button>
                        </div>
                    </div>
                </form>
            </div>
        </div>
    );
};