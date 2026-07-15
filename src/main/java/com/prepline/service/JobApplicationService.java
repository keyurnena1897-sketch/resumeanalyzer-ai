package com.prepline.service;
import com.prepline.dto.*;
import com.prepline.model.entity.AppUser;
import com.prepline.model.entity.JobApplication;
import com.prepline.repository.JobApplicationRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import java.util.List;
@Service
public class JobApplicationService {
 private final JobApplicationRepository repository;
 public JobApplicationService(JobApplicationRepository repository){this.repository=repository;}
 @Transactional public JobApplicationResponse save(AppUser user, SaveApplicationRequest request){
  if(request.sourceUrl()!=null&&!request.sourceUrl().isBlank()) { var existing=repository.findByUserIdAndSourceUrl(user.getId(),request.sourceUrl()); if(existing.isPresent()) return map(existing.get()); }
  JobApplication a=new JobApplication(); a.setUser(user); a.setTitle(request.title().trim()); a.setCompany(request.company().trim()); a.setLocation(clean(request.location(),250)); a.setSourceUrl(clean(request.sourceUrl(),2048)); repository.save(a); return map(a);
 }
 @Transactional public List<JobApplicationResponse> list(AppUser user){return repository.findByUserIdOrderByUpdatedAtDesc(user.getId()).stream().map(this::map).toList();}
 @Transactional public JobApplicationResponse update(AppUser user,Long id,UpdateApplicationRequest request){JobApplication a=owned(user,id); if(request.status()!=null)a.setStatus(request.status()); if(request.notes()!=null)a.setNotes(clean(request.notes(),5000)); if(request.followUpDate()!=null)a.setFollowUpDate(request.followUpDate()); return map(repository.save(a));}
 @Transactional public void delete(AppUser user,Long id){repository.delete(owned(user,id));}
 private JobApplication owned(AppUser u,Long id){return repository.findByIdAndUserId(id,u.getId()).orElseThrow(()->new java.util.NoSuchElementException("Tracked application not found."));}
 private JobApplicationResponse map(JobApplication a){return new JobApplicationResponse(a.getId(),a.getTitle(),a.getCompany(),a.getLocation(),a.getSourceUrl(),a.getStatus(),a.getNotes(),a.getFollowUpDate(),a.getUpdatedAt());}
 private String clean(String v,int max){if(v==null)return "";String x=v.trim();return x.length()>max?x.substring(0,max):x;}
}
