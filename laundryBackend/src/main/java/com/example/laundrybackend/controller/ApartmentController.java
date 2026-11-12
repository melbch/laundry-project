package com.example.laundrybackend.controller;

import com.example.laundrybackend.dto.ApartmentDetailResponse;
import com.example.laundrybackend.dto.ApartmentRequest;
import com.example.laundrybackend.dto.ApartmentResponse;
import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.security.CustomUserDetails;
import com.example.laundrybackend.service.ApartmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/apartments")
public class ApartmentController {

    private final ApartmentService apartmentService;

    public ApartmentController(ApartmentService apartmentService) {
        this.apartmentService = apartmentService;
    }

    @GetMapping
    public ResponseEntity<List<ApartmentResponse>> getAllApartments(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(apartmentService.getAllApartments(userDetails.getUsername()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApartmentDetailResponse> getApartmentById(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ApartmentDetailResponse apartment = apartmentService.getApartmentById(id, userDetails.getUsername());
        return ResponseEntity.ok(apartment);
    }

    @PostMapping
    public ResponseEntity<ApartmentResponse> createApartment(
            @RequestBody ApartmentRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ApartmentResponse created = apartmentService.createApartment(userDetails.getUsername(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApartmentResponse> updateApartment(
            @PathVariable Long id,
            @RequestBody ApartmentRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        ApartmentResponse updated = apartmentService.updateApartment(id, userDetails.getUsername(), request);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteApartment(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        apartmentService.deleteApartment(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}
