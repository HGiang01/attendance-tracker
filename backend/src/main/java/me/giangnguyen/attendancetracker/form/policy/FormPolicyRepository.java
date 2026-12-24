package me.giangnguyen.attendancetracker.form.policy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FormPolicyRepository extends JpaRepository<FormPolicy, UUID> {}
