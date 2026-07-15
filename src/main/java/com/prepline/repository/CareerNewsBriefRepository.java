package com.prepline.repository;
import com.prepline.model.entity.CareerNewsBrief;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
public interface CareerNewsBriefRepository extends JpaRepository<CareerNewsBrief,Long> {
 List<CareerNewsBrief> findByResumeIdAndFetchedAtAfterOrderByFetchedAtDesc(Long resumeId, Instant after);
 List<CareerNewsBrief> findTop6ByResumeIdOrderByFetchedAtDesc(Long resumeId);
 List<CareerNewsBrief> findByResumeId(Long resumeId);
}
