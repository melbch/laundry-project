package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.*;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.UserRepository;
import com.example.laundrybackend.security.CustomUserDetails;
import com.example.laundrybackend.service.ApartmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserRepository userRepository;
    private final ApartmentRepository apartmentRepository;
    private final ApartmentService apartmentService;
    private final PasswordEncoder passwordEncoder;

    public AdminController(
            UserRepository userRepository,
            ApartmentRepository apartmentRepository,
            ApartmentService apartmentService,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.apartmentRepository = apartmentRepository;
        this.apartmentService = apartmentService;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/users")
    public ResponseEntity<List<AdminUserDto>> getAllUsers(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<AdminUserDto> users = userRepository.findAll()
                .stream()
                .map(AdminUserDto::from)
                .toList();

        return ResponseEntity.ok(users);
    }

    @PostMapping("/users")
    public ResponseEntity<AdminUserDto> createUser(
            @RequestBody AdminCreateUserRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (request.name() == null || request.name().isBlank()
            || request.email() == null || request.email().isBlank()
            || request.password() == null || request.password().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name, email and password are required.");
        }

        if (userRepository.existsByEmail(request.email().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use.");
        }

        User caller = userDetails.getUser();
        BoardRole requestedRole = request.boardRole() != null ? request.boardRole() : BoardRole.NONE;
        if (requestedRole == BoardRole.SUPER_ADMIN && caller.getBoardRole() != BoardRole.SUPER_ADMIN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only SUPER_ADMIN can assign SUPER_ADMIN.");
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(request.email().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setUserType(request.userType() != null ? request.userType() : UserType.RESIDENT);
        user.setBoardRole(requestedRole);
        user.setParked(Boolean.TRUE.equals(request.parked()));

        if (request.apartmentId() != null) {
            Apartment apt = apartmentRepository.findById(request.apartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Apartment not found: " + request.apartmentId()));
            user.setApartment(apt);
        }

        if (user.getUserType() == UserType.SUBTENANT) {
            user.setLeaseStartDate(request.leaseStartDate());
            user.setLeaseEndDate(request.leaseEndDate());
        } else {
            user.setLeaseStartDate(null);
            user.setLeaseEndDate(null);
        }

        User saved = userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(AdminUserDto.from(saved));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<AdminUserDto> updateUser(
            @PathVariable Long id,
            @RequestBody AdminUpdateUserRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        User caller = userDetails.getUser();
        boolean callerIsSuperAdmin = caller.getBoardRole() == BoardRole.SUPER_ADMIN;

        if (request.boardRole() != null) {
            if (!callerIsSuperAdmin && (request.boardRole() == BoardRole.SUPER_ADMIN || caller.getId().equals(id))) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only SUPER_ADMIN can assign SUPER_ADMIN or change own board role."
                );
            }

            boolean removingLastSuperAdmin =
                    targetUser.getBoardRole() == BoardRole.SUPER_ADMIN
                    && request.boardRole() != BoardRole.SUPER_ADMIN
                    && countSuperAdmins() <= 1;

            if (removingLastSuperAdmin) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot remove the last SUPER_ADMIN.");
            }

            targetUser.setBoardRole(request.boardRole());
        }

        if (request.name() != null && !request.name().isBlank()) {
            targetUser.setName(request.name().trim());
        }
        if (request.email() != null && !request.email().isBlank()) {
            targetUser.setEmail(request.email().trim());
        }
        if (request.userType() != null) {
            targetUser.setUserType(request.userType());
        }
        if (request.parked() != null) {
            targetUser.setParked(request.parked());
        }

        if (request.apartmentId() != null) {
            Apartment apt = apartmentRepository.findById(request.apartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Apartment not found: " + request.apartmentId()));
            targetUser.setApartment(apt);
        } else {
            targetUser.setApartment(null);
        }

        if (targetUser.getUserType() == UserType.SUBTENANT) {
            targetUser.setLeaseStartDate(request.leaseStartDate());
            targetUser.setLeaseEndDate(request.leaseEndDate());
        } else {
            targetUser.setLeaseStartDate(null);
            targetUser.setLeaseEndDate(null);
        }

        User saved = userRepository.save(targetUser);
        return ResponseEntity.ok(AdminUserDto.from(saved));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        if (targetUser.getBoardRole() == BoardRole.SUPER_ADMIN && countSuperAdmins() <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete the last SUPER_ADMIN");
        }

        userRepository.delete(targetUser);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/users/{id}/board-role")
    public ResponseEntity<AdminUserDto> updateBoardRole(
            @PathVariable Long id,
            @RequestBody UpdateBoardRoleRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (request.boardRole() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "boardRole is required.");
        }

        User caller = userDetails.getUser();
        boolean calledIsSuperAdmin = caller.getBoardRole() == BoardRole.SUPER_ADMIN;

        if (!calledIsSuperAdmin && (request.boardRole() == BoardRole.SUPER_ADMIN || caller.getId().equals(id))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only SUPER_ADMIN can assign SUPER_ADMIN or change own board role."
            );
        }

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        boolean removingLastSuperAdmin =
                targetUser.getBoardRole() == BoardRole.SUPER_ADMIN
                && request.boardRole() != BoardRole.SUPER_ADMIN
                && countSuperAdmins() <= 1;

        if (removingLastSuperAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot remove the last SUPER_ADMIN."
            );
        }

        targetUser.setBoardRole(request.boardRole());
        User saved = userRepository.save(targetUser);
        return ResponseEntity.ok(AdminUserDto.from(saved));
    }

    @PutMapping("/users/{id}/parked")
    public ResponseEntity<AdminUserDto> updateParkedStatus(
            @PathVariable Long id,
            @RequestBody UpdateParkedRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        targetUser.setParked(request.parked());
        User saved = userRepository.save(targetUser);
        return ResponseEntity.ok(AdminUserDto.from(saved));
    }

    @GetMapping("/apartments")
    public ResponseEntity<List<ApartmentResponse>> getAllApartments(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(apartmentService.getAllApartments(userDetails.getUsername()));
    }

    @GetMapping("/apartments/{id}")
    public ResponseEntity<ApartmentDetailResponse> getApartmentById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(apartmentService.getApartmentById(id, userDetails.getUsername()));
    }

    @PostMapping("/apartments")
    public ResponseEntity<ApartmentResponse> createApartment(
            @RequestBody ApartmentRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (request.apartmentNumber() == null || request.apartmentNumber().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "apartmentNumber is required.");
        }

        ApartmentResponse created = apartmentService.createApartment(
                userDetails.getUsername(),
                new ApartmentRequest(request.apartmentNumber().trim())
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/apartments/{id}")
    public ResponseEntity<ApartmentResponse> updateApartment(
            @PathVariable Long id,
            @RequestBody ApartmentRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        if (request.apartmentNumber() == null || request.apartmentNumber().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "apartmentNumber is required.");
        }

        ApartmentResponse updated = apartmentService.updateApartment(
                id,
                userDetails.getUsername(),
                new ApartmentRequest(request.apartmentNumber().trim())
        );
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/apartments/{id}")
    public ResponseEntity<Void> deleteApartment(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        apartmentService.deleteApartment(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }

    private long countSuperAdmins() {
        return userRepository.findAll()
                .stream()
                .filter(u -> u.getBoardRole() == BoardRole.SUPER_ADMIN)
                .count();
    }
}
