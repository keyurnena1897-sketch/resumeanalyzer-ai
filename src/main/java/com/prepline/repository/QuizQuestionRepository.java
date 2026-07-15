package com.prepline.repository; import com.prepline.model.entity.QuizQuestion; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface QuizQuestionRepository extends JpaRepository<QuizQuestion,Long>{ List<QuizQuestion> findByBatchIdAndUserIdOrderByIdAsc(String batchId,Long userId); List<QuizQuestion> findByResumeId(Long resumeId); }
