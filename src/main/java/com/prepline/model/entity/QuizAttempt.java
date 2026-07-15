package com.prepline.model.entity;
import jakarta.persistence.*; import java.time.Instant;
/** Field names/columns remain compatible with existing quiz_attempts data from earlier releases. */
@Entity @Table(name="quiz_attempts",indexes=@Index(name="idx_attempt_user_completed",columnList="user_id,completed_at"))
public class QuizAttempt {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="batch_id",nullable=false,length=64) private String batchId;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="user_id",nullable=false) private AppUser user;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="resume_id",nullable=false) private Resume resume;
 @Column(nullable=false) private Integer score;
 @Column(name="correct_answers") private Integer correctAnswers;
 @Column(name="total_questions") private Integer totalQuestions;
 @Column(name="total") private Integer legacyTotal;
 @Lob @Column(name="submitted_answers_json",columnDefinition="TEXT") private String submittedAnswersJson="{}";
 @Column(name="completed_at",nullable=false) private Instant completedAt=Instant.now();
 public QuizAttempt(){} public Long getId(){return id;} public String getBatchId(){return batchId;} public void setBatchId(String b){batchId=b;} public AppUser getUser(){return user;} public void setUser(AppUser u){user=u;} public Resume getResume(){return resume;} public void setResume(Resume r){resume=r;} public Integer getScore(){return score;} public void setScore(Integer s){score=s;} public Integer getCorrectAnswers(){return correctAnswers;} public void setCorrectAnswers(Integer n){correctAnswers=n;} public Integer getTotalQuestions(){return totalQuestions;} public void setTotalQuestions(Integer n){totalQuestions=n;legacyTotal=n;} public String getSubmittedAnswersJson(){return submittedAnswersJson;} public void setSubmittedAnswersJson(String s){submittedAnswersJson=s;} public Instant getCompletedAt(){return completedAt;}
}
