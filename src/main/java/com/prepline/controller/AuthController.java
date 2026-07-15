package com.prepline.controller;

import com.prepline.dto.AuthRequest;
import com.prepline.dto.AuthResponse;
import com.prepline.dto.RegistrationRequest;
import com.prepline.model.entity.AppUser;
import com.prepline.repository.AppUserRepository;
import com.prepline.service.CustomUserDetailsService;
import com.prepline.service.JwtService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final long jwtExpirationMs;
    private final boolean secureCookie;

    public AuthController(AppUserRepository userRepository, PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager, CustomUserDetailsService userDetailsService,
                          JwtService jwtService, @Value("${app.jwt.expiration-ms}") long jwtExpirationMs,
                          @Value("${app.cookie.secure:false}") boolean secureCookie) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.jwtService = jwtService;
        this.jwtExpirationMs = jwtExpirationMs;
        this.secureCookie = secureCookie;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegistrationRequest request, HttpServletResponse response) {
        String email = canonicalEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        AppUser user = new AppUser();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("USER");
        userRepository.save(user);
        UserDetails details = userDetailsService.loadUserByUsername(email);
        String token = jwtService.generateToken(details);
        writeAuthCookie(response, token);
        return new AuthResponse(token, "Bearer", user.getFullName(), user.getEmail());
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody AuthRequest request, HttpServletResponse response) {
        String email = canonicalEmail(request.email());
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));
        UserDetails details = (UserDetails) authentication.getPrincipal();
        AppUser user = userRepository.findByEmail(email).orElseThrow(() -> new java.util.NoSuchElementException("Account not found."));
        String token = jwtService.generateToken(details);
        writeAuthCookie(response, token);
        return new AuthResponse(token, "Bearer", user.getFullName(), user.getEmail());
    }

    @GetMapping("/session")
    public org.springframework.http.ResponseEntity<AuthResponse> session(@AuthenticationPrincipal UserDetails principal, HttpServletResponse response) {
        // A first-time visitor is normal, not an application error. Returning 204 prevents a noisy browser console 401.
        if (principal == null) return org.springframework.http.ResponseEntity.noContent().build();
        AppUser user = userRepository.findByEmail(principal.getUsername()).orElseThrow(() -> new java.util.NoSuchElementException("Account not found."));
        String token = jwtService.generateToken(principal);
        writeAuthCookie(response, token);
        return org.springframework.http.ResponseEntity.ok(new AuthResponse(token, "Bearer", user.getFullName(), user.getEmail()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from("PREPLINE_AUTH", "").httpOnly(true).secure(secureCookie).sameSite("Lax").path("/").maxAge(0).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void writeAuthCookie(HttpServletResponse response, String token) {
        ResponseCookie cookie = ResponseCookie.from("PREPLINE_AUTH", token).httpOnly(true).secure(secureCookie).sameSite("Lax").path("/")
                .maxAge(java.time.Duration.ofMillis(jwtExpirationMs)).build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String canonicalEmail(String email) { return email.trim().toLowerCase(Locale.ROOT); }
}
