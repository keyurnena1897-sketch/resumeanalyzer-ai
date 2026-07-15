package com.prepline.repository;
import com.prepline.model.entity.JobApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {
 List<JobApplication> findByUserIdOrderByUpdatedAtDesc(Long userId);
 Optional<JobApplication> findByIdAndUserId(Long id, Long userId);
 Optional<JobApplication> findByUserIdAndSourceUrl(Long userId, String sourceUrl);
}
