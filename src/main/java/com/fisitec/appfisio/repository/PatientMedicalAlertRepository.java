package com.fisitec.appfisio.repository;

import com.fisitec.appfisio.entity.PatientMedicalAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PatientMedicalAlertRepository extends JpaRepository<PatientMedicalAlert, String> {

    Optional<PatientMedicalAlert> findByPatientId(String patientId);

    boolean existsByPatientId(String patientId);

    void deleteByPatientId(String patientId);
}