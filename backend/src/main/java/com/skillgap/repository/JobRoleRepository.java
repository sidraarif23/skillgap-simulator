package com.skillgap.repository;

import com.skillgap.model.JobRole;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface JobRoleRepository extends JpaRepository<JobRole, Long> {
    List<JobRole> findAllByOrderByIdAsc();
}
