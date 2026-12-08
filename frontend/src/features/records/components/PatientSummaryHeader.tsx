import { useState, useMemo } from 'react';
import { ChevronRight, CheckCircle2, Dumbbell } from 'lucide-react';
import type { PatientSummaryDTO } from '../../../types/patient';

interface PatientSummaryHeaderProps {
    summary: PatientSummaryDTO;
    canEditAlerts: boolean;
    onEditAlerts: () => void;
    onOpenClinicalHistory?: (historyId: string) => void;
    currentAppointmentId?: number;
}

interface PastConsultationItem {
    id: string;
    dateIso: string;
    diagnosis: string;
    plan: string;
    historyId?: string;
}

export const PatientSummaryHeader = ({
    summary,
    canEditAlerts,
    onEditAlerts,
    onOpenClinicalHistory,
    currentAppointmentId,
}: PatientSummaryHeaderProps) => {
    const [activeTab, setActiveTab] = useState<'RESUMEN' | 'CITAS'>('RESUMEN');
    const [expandedId, setExpandedId] = useState<string | null | undefined>(undefined);
    const [expandedFullNoteIds, setExpandedFullNoteIds] = useState<Record<string, boolean>>({});

    const {
        patient,
        recordNumber,
        medicalAlerts,
        clinicalHistories,
        recentMedicalRecords,
        recentAppointments,
        activePackages,
        activePrescriptions,
    } = summary;

    const displayName = patient.fullName || patient.username;
    const initials = displayName
        .split(' ')
        .filter(Boolean)
        .slice(0, 2)
        .map((part) => part[0]?.toUpperCase())
        .join('');

    // Unificamos evaluaciones, notas clínicas y sesiones previas en la línea de tiempo "Consultas anteriores"
    const pastConsultations = useMemo<PastConsultationItem[]>(() => {
        const items: PastConsultationItem[] = [];

        clinicalHistories.forEach((h) => {
            const evalLabel =
                h.evaluationType === 'VALORACION_INICIAL' ? 'Valoración inicial' : 'Reevaluación de progreso';
            items.push({
                id: `hist-${h.id}`,
                dateIso: h.createdAt,
                diagnosis: h.mainDiagnosis || evalLabel,
                plan: `${evalLabel} • Dolor EVA: ${h.painLevel ?? 0}/10 (${h.physiotherapistName})`,
                historyId: h.id,
            });
        });

        recentMedicalRecords.forEach((r) => {
            items.push({
                id: `rec-${r.id}`,
                dateIso: r.createdAt,
                diagnosis: r.diagnosis,
                plan: r.notes,
            });
        });

        recentAppointments
            .filter(
                (a) =>
                    a.id !== currentAppointmentId &&
                    (Boolean(a.clinicalNotes && a.clinicalNotes.trim()) || a.status === 'COMPLETED')
            )
            .forEach((a) => {
                items.push({
                    id: `apt-${a.id}`,
                    dateIso: a.appointmentDate,
                    diagnosis: a.reason || a.appointmentType?.replace('_', ' ') || 'Sesión de fisioterapia',
                    plan: a.clinicalNotes?.trim() || a.treatmentName || 'Sesión completada',
                });
            });

        return items.sort((a, b) => new Date(b.dateIso).getTime() - new Date(a.dateIso).getTime());
    }, [clinicalHistories, recentMedicalRecords, recentAppointments, currentAppointmentId]);

    // Por defecto abrimos la consulta más reciente (igual que en Huli)
    const currentExpandedId =
        expandedId === undefined ? (pastConsultations[0]?.id ?? null) : expandedId;

    const formatShortDate = (isoStr: string) => {
        try {
            return new Date(isoStr).toLocaleDateString('es-MX', {
                month: 'short',
                day: 'numeric',
                year: 'numeric',
            });
        } catch {
            return isoStr;
        }
    };

    const formatDateTime = (isoStr: string) => {
        try {
            return new Date(isoStr).toLocaleString('es-MX', {
                month: 'short',
                day: 'numeric',
                year: 'numeric',
                hour: '2-digit',
                minute: '2-digit',
            });
        } catch {
            return isoStr;
        }
    };

    return (
        <aside className="w-full lg:w-80 shrink-0 bg-white border-b lg:border-b-0 lg:border-r border-slate-200 flex flex-col lg:max-h-[90vh]">
            {/* Cabecera vertical estilo Huli: Foto circular + Nombre + N° Expediente */}
            <div className="p-5 pb-0">
                <div className="flex items-center gap-3.5">
                    {patient.avatarUrl ? (
                        <img
                            src={patient.avatarUrl}
                            alt={displayName}
                            className="w-14 h-14 rounded-full object-cover border border-slate-200 shrink-0"
                        />
                    ) : (
                        <div className="w-14 h-14 rounded-full bg-teal-50 text-teal-700 border border-teal-200 flex items-center justify-center font-extrabold text-lg shrink-0">
                            {initials || 'P'}
                        </div>
                    )}
                    <div className="min-w-0">
                        <h3 className="text-base font-bold text-slate-900 truncate" title={displayName}>
                            {displayName}
                        </h3>
                        <p className="text-xs font-semibold text-slate-500 mt-0.5">
                            N° {recordNumber}
                        </p>
                    </div>
                </div>

                {/* Insignias compactas si tiene paquete o rutina activa */}
                {(activePackages.length > 0 || activePrescriptions.length > 0) && (
                    <div className="flex flex-wrap gap-1.5 mt-3">
                        {activePackages.length > 0 && (
                            <span className="inline-flex items-center gap-1 text-[11px] font-bold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200">
                                <CheckCircle2 className="w-3 h-3" />
                                Bono: {activePackages[0].remainingSessions}/{activePackages[0].totalSessions}
                            </span>
                        )}
                        {activePrescriptions.length > 0 && (
                            <span className="inline-flex items-center gap-1 text-[11px] font-bold px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-700 border border-indigo-200">
                                <Dumbbell className="w-3 h-3" />
                                {activePrescriptions.length} rutina(s)
                            </span>
                        )}
                    </div>
                )}

                {/* Pestañas pegadas: Resumen | Historial de citas */}
                <div className="grid grid-cols-2 mt-4 border-b border-slate-200 text-center">
                    <button
                        type="button"
                        onClick={() => setActiveTab('RESUMEN')}
                        className={`pb-2.5 text-xs font-bold border-b-2 transition cursor-pointer ${activeTab === 'RESUMEN'
                            ? 'border-teal-600 text-teal-600'
                            : 'border-transparent text-slate-500 hover:text-slate-800'
                            }`}
                    >
                        Resumen
                    </button>
                    <button
                        type="button"
                        onClick={() => setActiveTab('CITAS')}
                        className={`pb-2.5 text-xs font-bold border-b-2 transition cursor-pointer ${activeTab === 'CITAS'
                            ? 'border-teal-600 text-teal-600'
                            : 'border-transparent text-slate-500 hover:text-slate-800'
                            }`}
                    >
                        Historial de citas
                    </button>
                </div>
            </div>

            {/* Cuerpo desplazable verticalmente */}
            <div className="flex-1 lg:overflow-y-auto">
                {activeTab === 'RESUMEN' ? (
                    <div>
                        {/* Bloque 1: Antecedentes patológicos */}
                        <div className="p-5 border-b border-slate-200 space-y-2">
                            <h4 className="text-sm font-extrabold text-slate-900">
                                Antecedentes patológicos
                            </h4>
                            {medicalAlerts?.pathologicalHistory ? (
                                <p className="text-xs text-slate-700 whitespace-pre-line leading-relaxed">
                                    {medicalAlerts.pathologicalHistory}
                                </p>
                            ) : (
                                <p className="text-xs text-slate-500 leading-relaxed">
                                    No se han ingresado antecedentes patológicos.
                                </p>
                            )}
                            {canEditAlerts && (
                                <button
                                    type="button"
                                    onClick={onEditAlerts}
                                    className="block pt-1 text-[11px] font-extrabold uppercase tracking-wide text-teal-600 hover:text-teal-800 cursor-pointer"
                                >
                                    IR A ANTECEDENTES PATOLÓGICOS
                                </button>
                            )}
                        </div>

                        {/* Bloque 2: Alergias */}
                        <div className="p-5 border-b border-slate-200 space-y-2">
                            <h4 className="text-sm font-extrabold text-slate-900">Alergias</h4>
                            {medicalAlerts?.allergies ? (
                                <p className="text-xs font-semibold text-rose-700 bg-rose-50 px-2.5 py-1.5 rounded-lg border border-rose-100 whitespace-pre-line leading-relaxed">
                                    {medicalAlerts.allergies}
                                </p>
                            ) : (
                                <p className="text-xs text-slate-500 leading-relaxed">
                                    No se han ingresado alergias.
                                </p>
                            )}
                            {canEditAlerts && (
                                <button
                                    type="button"
                                    onClick={onEditAlerts}
                                    className="block pt-1 text-[11px] font-extrabold uppercase tracking-wide text-teal-600 hover:text-teal-800 cursor-pointer"
                                >
                                    IR A ALERGIAS
                                </button>
                            )}
                        </div>

                        {/* Bloque 3: Medicación actual */}
                        <div className="p-5 space-y-2">
                            <h4 className="text-sm font-extrabold text-slate-900">
                                Medicación actual
                            </h4>
                            {medicalAlerts?.currentMedications ? (
                                <p className="text-xs text-slate-700 whitespace-pre-line leading-relaxed">
                                    {medicalAlerts.currentMedications}
                                </p>
                            ) : (
                                <p className="text-xs text-slate-500 leading-relaxed">
                                    No se ha ingresado medicación actual.
                                </p>
                            )}
                            {canEditAlerts && (
                                <button
                                    type="button"
                                    onClick={onEditAlerts}
                                    className="block pt-1 text-[11px] font-extrabold uppercase tracking-wide text-teal-600 hover:text-teal-800 cursor-pointer"
                                >
                                    IR A MEDICACIÓN ACTUAL
                                </button>
                            )}
                        </div>

                        {/* Franja divisora gris: Consultas anteriores */}
                        <div className="bg-slate-100 px-5 py-2.5 border-y border-slate-200">
                            <span className="text-xs font-bold text-slate-600">
                                Consultas anteriores
                            </span>
                        </div>

                        {/* Acordeón por fecha estilo Imagen 3 */}
                        {pastConsultations.length === 0 ? (
                            <div className="p-5 text-xs text-slate-400 italic">
                                Sin consultas anteriores registradas.
                            </div>
                        ) : (
                            <div className="divide-y divide-slate-200">
                                {pastConsultations.map((item) => {
                                    const isExpanded = currentExpandedId === item.id;
                                    const showFullText = Boolean(expandedFullNoteIds[item.id]);

                                    return (
                                        <div key={item.id} className="p-5">
                                            <button
                                                type="button"
                                                onClick={() =>
                                                    setExpandedId(isExpanded ? null : item.id)
                                                }
                                                className="w-full flex items-center justify-between text-left cursor-pointer"
                                            >
                                                <span className="text-sm font-extrabold text-slate-900">
                                                    {formatShortDate(item.dateIso)}
                                                </span>
                                                <ChevronRight
                                                    className={`w-4 h-4 text-slate-500 transition-transform duration-200 ${isExpanded ? '-rotate-90' : 'rotate-90'
                                                        }`}
                                                />
                                            </button>

                                            {isExpanded && (
                                                <div className="mt-3 space-y-2.5 text-xs animate-in fade-in duration-150">
                                                    <div>
                                                        <p className="text-[11px] font-semibold text-slate-500">
                                                            Impresión diagnóstica
                                                        </p>
                                                        <p className="text-slate-800 font-semibold mt-0.5">
                                                            - {item.diagnosis}
                                                        </p>
                                                    </div>

                                                    <div>
                                                        <p className="text-[11px] font-semibold text-slate-500">
                                                            Plan de manejo
                                                        </p>
                                                        <p
                                                            className={`text-slate-700 mt-0.5 whitespace-pre-line ${showFullText ? '' : 'line-clamp-3'
                                                                }`}
                                                        >
                                                            - {item.plan}
                                                        </p>
                                                    </div>

                                                    {item.historyId && onOpenClinicalHistory ? (
                                                        <button
                                                            type="button"
                                                            onClick={() =>
                                                                onOpenClinicalHistory(item.historyId!)
                                                            }
                                                            className="w-full pt-1 text-center text-[11px] font-extrabold uppercase tracking-wide text-teal-600 hover:text-teal-800 cursor-pointer"
                                                        >
                                                            VER CONSULTA COMPLETA
                                                        </button>
                                                    ) : (
                                                        item.plan.length > 120 && (
                                                            <button
                                                                type="button"
                                                                onClick={() =>
                                                                    setExpandedFullNoteIds((prev) => ({
                                                                        ...prev,
                                                                        [item.id]: !prev[item.id],
                                                                    }))
                                                                }
                                                                className="w-full pt-1 text-center text-[11px] font-extrabold uppercase tracking-wide text-teal-600 hover:text-teal-800 cursor-pointer"
                                                            >
                                                                {showFullText
                                                                    ? 'OCULTAR DETALLE'
                                                                    : 'VER CONSULTA COMPLETA'}
                                                            </button>
                                                        )
                                                    )}
                                                </div>
                                            )}
                                        </div>
                                    );
                                })}
                            </div>
                        )}
                    </div>
                ) : (
                    /* Pestaña 2: Historial de citas */
                    <div className="divide-y divide-slate-100">
                        {recentAppointments.length === 0 ? (
                            <p className="p-5 text-xs text-slate-400 italic">
                                Este paciente aún no registra citas.
                            </p>
                        ) : (
                            recentAppointments.map((apt) => (
                                <div key={apt.id} className="p-4 space-y-1">
                                    <div className="flex items-center justify-between gap-2">
                                        <span className="text-xs font-bold text-slate-900">
                                            {formatDateTime(apt.appointmentDate)}
                                        </span>
                                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-slate-100 text-slate-700">
                                            {apt.status === 'COMPLETED'
                                                ? 'Completada'
                                                : apt.status === 'SCHEDULED'
                                                    ? 'Programada'
                                                    : apt.status}
                                        </span>
                                    </div>
                                    <p className="text-xs text-slate-600">
                                        {apt.appointmentType?.replace('_', ' ') || 'Consulta'} •{' '}
                                        {apt.reason}
                                    </p>
                                    {apt.id === currentAppointmentId && (
                                        <span className="inline-block text-[10px] font-extrabold uppercase text-indigo-600">
                                            • Sesión abierta actualmente
                                        </span>
                                    )}
                                </div>
                            ))
                        )}
                    </div>
                )}
            </div>
        </aside>
    );
};