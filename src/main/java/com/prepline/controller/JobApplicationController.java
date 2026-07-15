package com.prepline.controller;
import com.prepline.dto.*;
import com.prepline.model.entity.AppUser;
import com.prepline.repository.AppUserRepository;
import com.prepline.service.JobApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/applications")
public class JobApplicationController {
 private final JobApplicationService service; private final AppUserRepository users;
 public JobApplicationController(JobApplicationService service,AppUserRepository users){this.service=service;this.users=users;}
 @GetMapping public List<JobApplicationResponse> list(@AuthenticationPrincipal UserDetails p){return service.list(user(p));}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) public JobApplicationResponse save(@AuthenticationPrincipal UserDetails p,@Valid @RequestBody SaveApplicationRequest r){return service.save(user(p),r);}
 @PatchMapping("/{id}") public JobApplicationResponse update(@AuthenticationPrincipal UserDetails p,@PathVariable Long id,@Valid @RequestBody UpdateApplicationRequest r){return service.update(user(p),id,r);}
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@AuthenticationPrincipal UserDetails p,@PathVariable Long id){service.delete(user(p),id);}
 private AppUser user(UserDetails p){return users.findByEmail(p.getUsername()).orElseThrow(()->new java.util.NoSuchElementException("Account not found."));}
}
