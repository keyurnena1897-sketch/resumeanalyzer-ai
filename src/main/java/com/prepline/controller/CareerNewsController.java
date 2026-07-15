package com.prepline.controller;
import com.prepline.dto.CareerNewsResponse;
import com.prepline.model.entity.AppUser;
import com.prepline.repository.AppUserRepository;
import com.prepline.service.CareerNewsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/news")
public class CareerNewsController {
 private final CareerNewsService service; private final AppUserRepository users;
 public CareerNewsController(CareerNewsService service,AppUserRepository users){this.service=service;this.users=users;}
 @GetMapping("/resumes/{resumeId}") public CareerNewsResponse news(@AuthenticationPrincipal UserDetails p,@PathVariable Long resumeId){AppUser u=users.findByEmail(p.getUsername()).orElseThrow(()->new java.util.NoSuchElementException("Account not found."));return service.news(u,resumeId);}
 @PostMapping("/resumes/{resumeId}/refresh") public CareerNewsResponse refresh(@AuthenticationPrincipal UserDetails p,@PathVariable Long resumeId){AppUser u=users.findByEmail(p.getUsername()).orElseThrow(()->new java.util.NoSuchElementException("Account not found."));return service.refreshToday(u,resumeId);}
}
