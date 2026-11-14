package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.CreateUserRequest;
import com.example.laundrybackend.dto.UpdateUserRequest;
import com.example.laundrybackend.dto.UserProfileResponse;
import com.example.laundrybackend.security.CustomUserDetails;
import com.example.laundrybackend.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/profile")
    public ResponseEntity<UserProfileResponse> getMyProfile(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userService.getProfile(userDetails.getUsername()));
    }

    @GetMapping
    public ResponseEntity<List<UserProfileResponse>> getAllUsers(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (!userDetails.getUser().isAdmin()) {
            throw new AccessDeniedException("Access denied.");
        }
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserProfileResponse> getUserById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        if (!userDetails.getUser().isAdmin()) {
            throw new AccessDeniedException("Access denied.");
        }

        UserProfileResponse userResponse = userService.getUserProfileById(id);

        return ResponseEntity.ok(userResponse);

    }

    @PostMapping
    public ResponseEntity<UserProfileResponse> createUser(
            @RequestBody CreateUserRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (!userDetails.getUser().isAdmin()) {
            throw new AccessDeniedException("Access denied.");
        }
        UserProfileResponse created = userService.createUser(request, userDetails.getUser());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserProfileResponse> updateUser(
            @PathVariable Long id,
            @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (!userDetails.getUser().isAdmin()) {
            throw new AccessDeniedException("Access denied.");
        }
        UserProfileResponse updated = userService.updateUser(id, request, userDetails.getUser());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (!userDetails.getUser().isAdmin()) {
            throw new AccessDeniedException("Access denied.");
        }
        userService.deleteUser(id, userDetails.getUser());
        return ResponseEntity.noContent().build();
    }
}
