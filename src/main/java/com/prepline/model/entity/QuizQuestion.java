package com.prepline.model.entity;
import jakarta.persistence.*; import java.time.Instant; import java.util.*;
@Entity @Table(name="quiz_questions",indexes=@Index(name="idx_quiz_batch_user",columnList="batch_id,user_id"))
public class QuizQuestion {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="batch_id",nullable=false,length=64) private String batchId;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="user_id",nullable=false) private AppUser user;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="resume_id",nullable=false) private Resume resume;
 @Lob @Column(nullable=false,columnDefinition="TEXT") private String questionText;
 @ElementCollection(fetch=FetchType.EAGER) @CollectionTable(name="quiz_question_options",joinColumns=@JoinColumn(name="question_id")) @OrderColumn(name="option_order") @Column(name="option_text",length=1000,nullable=false) private List<String> options=new ArrayList<>();
 @Column(nullable=false,length=1000) private String correctAnswer;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt=Instant.now();
 public QuizQuestion(){} public Long getId(){return id;} public String getBatchId(){return batchId;} public void setBatchId(String b){batchId=b;} public AppUser getUser(){return user;} public void setUser(AppUser u){user=u;} public Resume getResume(){return resume;} public void setResume(Resume r){resume=r;} public String getQuestionText(){return questionText;} public void setQuestionText(String q){questionText=q;} public List<String> getOptions(){return options;} public void setOptions(List<String> o){options=new ArrayList<>(o);} public String getCorrectAnswer(){return correctAnswer;} public void setCorrectAnswer(String c){correctAnswer=c;}
}
