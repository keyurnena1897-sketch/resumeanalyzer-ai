package com.prepline.repository; import com.prepline.model.entity.QuizAttempt; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface QuizAttemptRepository extends JpaRepository<QuizAttempt,Long>{ List<QuizAttempt> findByUserIdOrderByCompletedAtDesc(Long userId); List<QuizAttempt> findByResumeId(Long resumeId); }
