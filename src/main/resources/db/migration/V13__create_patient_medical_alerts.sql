-- Migración V13: Tabla dedicada para alertas médicas rápidas del paciente (cifradas con AES-GCM)
CREATE TABLE patient_medical_alerts
    (
        id                   VARCHAR2(255) PRIMARY KEY          ,
        patient_id           VARCHAR2(255) NOT NULL UNIQUE      ,
        allergies            CLOB                               ,
        pathological_history CLOB                               ,
        current_medications  CLOB                               ,
        created_by           VARCHAR2(255)                      ,
        created_at           TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        updated_by           VARCHAR2(255)                      ,
        updated_at           TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
        CONSTRAINT fk_pma_patient FOREIGN KEY (patient_id) REFERENCES users(id)
    );