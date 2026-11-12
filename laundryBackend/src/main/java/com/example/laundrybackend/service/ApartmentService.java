package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.ApartmentDetailResponse;
import com.example.laundrybackend.dto.ApartmentRequest;
import com.example.laundrybackend.dto.ApartmentResponse;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.BookingRepository;
import com.example.laundrybackend.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class ApartmentService {

    private final ApartmentRepository apartmentRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;

    public ApartmentService(ApartmentRepository apartmentRepository,
                            UserRepository userRepository,
                            BookingRepository bookingRepository) {
        this.apartmentRepository = apartmentRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
    }

    public List<ApartmentResponse> getAllApartments(String email) {
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (!currentUser.isAdmin()) {
            throw new AccessDeniedException("You do not have permission to view all apartments.");
        }

        return apartmentRepository.findAll().stream()
                .map(ApartmentResponse::from)
                .toList();
    }

    public ApartmentDetailResponse getApartmentById(Long id, String email) {
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (!currentUser.isAdmin()) {
            throw new AccessDeniedException("You do not have permission to view this apartment.");
        }

        Apartment apartment = apartmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Apartment not found with id: " + id));

        return ApartmentDetailResponse.from(apartment, currentUser);
    }

    public ApartmentResponse createApartment(String email, ApartmentRequest request) {
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (!currentUser.isSuperAdmin()) {
            throw new AccessDeniedException("Only super administrators can create new apartments.");
        }

        if (apartmentRepository.existsByApartmentNumber(request.apartmentNumber())) {
            throw new IllegalStateException("An apartment with number " + request.apartmentNumber() + " already exists.");
        }

        Apartment apartment = new Apartment(request.apartmentNumber());
        Apartment savedApartment = apartmentRepository.save(apartment);

        return ApartmentResponse.from(savedApartment);
    }

    public ApartmentResponse updateApartment(Long id, String email, ApartmentRequest request) {
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (!currentUser.isSuperAdmin()) {
            throw new AccessDeniedException("Only super administrators can update apartments.");
        }

        Apartment apartment = apartmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Apartment not found with id: " + id));

        if (!apartment.getApartmentNumber().equals(request.apartmentNumber())
                && apartmentRepository.existsByApartmentNumber(request.apartmentNumber())) {
            throw new IllegalStateException("An apartment with number " + request.apartmentNumber() + " already exists.");
        }

        apartment.setApartmentNumber(request.apartmentNumber());
        Apartment updatedApartment = apartmentRepository.save(apartment);

        return ApartmentResponse.from(updatedApartment);
    }

    public void deleteApartment(Long id, String email) {
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (!currentUser.isSuperAdmin()) {
            throw new AccessDeniedException("Only super administrators can delete apartments.");
        }

        Apartment apartment = apartmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Apartment not found with id: " + id));

        if (!apartment.getUsers().isEmpty()) {
            throw new IllegalStateException("Cannot delete apartment because it still has active residents.");
        }

        boolean hasActiveBookings = bookingRepository.existsByApartmentIdAndBookingDateGreaterThanEqual(id, LocalDate.now());
        if (hasActiveBookings) {
            throw new IllegalStateException("Cannot delete apartment because it has active future bookings.");
        }

        apartmentRepository.delete(apartment);
    }
}
