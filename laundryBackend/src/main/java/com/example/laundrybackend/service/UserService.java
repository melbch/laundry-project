package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.CreateUserRequest;
import com.example.laundrybackend.dto.UpdateUserRequest;
import com.example.laundrybackend.dto.UserProfileResponse;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.*;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.BookingRepository;
import com.example.laundrybackend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final ApartmentRepository apartmentRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final ZoneId STOCKHOLM_ZONE = ZoneId.of("Europe/Stockholm");

    public UserService(
            UserRepository userRepository,
            ApartmentRepository apartmentRepository,
            BookingRepository bookingRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.apartmentRepository = apartmentRepository;
        this.bookingRepository = bookingRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserProfileResponse getProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        List<Booking> userBookings = bookingRepository.findByUser(user);

        return UserProfileResponse.from(user, userBookings);
    }

    public List<UserProfileResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> UserProfileResponse.from(user, bookingRepository.findByUser(user)))
                .toList();
    }

    public UserProfileResponse getUserProfileById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        List<Booking> userBookings = bookingRepository.findByUser(user);

        return UserProfileResponse.from(user, userBookings);
    }

    public UserProfileResponse createUser(CreateUserRequest request, User currentUser) {
        Apartment apartment = apartmentRepository.findById(request.apartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Apartment not found with id: " + request.apartmentId()));

        if (request.boardRole() != null && request.boardRole() != BoardRole.NONE) {
            if (!currentUser.isSuperAdmin()) {
                throw new AccessDeniedException("Only SuperAdmin can create users with board roles.");
            }
        }

        if (request.userType() == UserType.RESIDENT && request.leaseEndDate() != null) {
            throw new IllegalArgumentException("Regular residents cannot have a lease end date.");
        }
        if (request.userType() == UserType.SUBTENANT && request.leaseEndDate() == null) {
            throw new IllegalArgumentException("Subtenants must have a lease end date.");
        }

        User newUser = new User(
                request.name(),
                request.email(),
                passwordEncoder.encode(request.password()),
                request.userType(),
                apartment
        );

        if (request.boardRole() != null) {
            newUser.setBoardRole(request.boardRole());
        }

        if (request.leaseStartDate() != null) {
            newUser.setLeaseStartDate(request.leaseStartDate());
        }

        if (request.leaseEndDate() != null) {
            newUser.setLeaseEndDate(request.leaseEndDate());
        }

        User savedUser = userRepository.save(newUser);
        return UserProfileResponse.from(savedUser, List.of());
    }

    public UserProfileResponse updateUser(Long id, UpdateUserRequest request, User currentUser) {
        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        if (request.boardRole() != null && request.boardRole() != targetUser.getBoardRole()) {
            if (!currentUser.isSuperAdmin()) {
                throw new AccessDeniedException("Only SuperAdmin can change board roles.");
            }

            if (targetUser.getBoardRole() == BoardRole.SUPER_ADMIN && request.boardRole() != BoardRole.SUPER_ADMIN) {
                long superAdminCount = userRepository.countByBoardRole(BoardRole.SUPER_ADMIN);
                if (superAdminCount <= 1) {
                    throw new IllegalStateException("Cannot remove the last SUPER_ADMIN from the system.");
                }
            }
        }

        UserType typeToCheck = request.userType() != null ? request.userType() : targetUser.getUserType();
        LocalDate endDateToCheck = request.leaseEndDate() != null ? request.leaseEndDate() : targetUser.getLeaseEndDate();

        if (typeToCheck == UserType.RESIDENT && endDateToCheck != null) {
            throw new IllegalArgumentException("Regular residents cannot have a lease end date.");
        }
        if (typeToCheck == UserType.SUBTENANT && endDateToCheck == null) {
            throw new IllegalArgumentException("Subtenants must have a lease end date");
        }

        if (request.name() != null) targetUser.setName(request.name());
        if (request.email() != null) targetUser.setEmail(request.email());
        if (request.userType() != null) targetUser.setUserType(request.userType());
        if (request.boardRole() != null) targetUser.setBoardRole(request.boardRole());
        if (request.parked() != null) targetUser.setParked(request.parked());

        if (request.leaseStartDate() != null) targetUser.setLeaseStartDate(request.leaseStartDate());
        targetUser.setLeaseEndDate(request.leaseEndDate());

        if (request.apartmentId() != null) {
            Apartment newApartment = apartmentRepository.findById(request.apartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Apartment not found."));

            if (targetUser.getApartment() == null || !targetUser.getApartment().getId().equals(newApartment.getId())) {

                List<Booking> userBookings = bookingRepository.findByUser(targetUser);
                boolean movingUserHasActiveBookings = userBookings.stream()
                        .anyMatch(b -> !b.getBookingDate().isBefore(LocalDate.now()));

                List<Booking> apartmentBookings = bookingRepository.findByApartmentId(newApartment.getId());
                boolean targetApartmentHasActiveBookings = apartmentBookings.stream()
                        .anyMatch(b -> !b.getBookingDate().isBefore(LocalDate.now()));

                if (targetApartmentHasActiveBookings && movingUserHasActiveBookings) {
                    throw new IllegalStateException(
                            "Cannot move user: Both the source and target households have active bookings. " +
                                    "Please cancel the conflicting bookings before moving the resident."
                    );
                }

                for (Booking booking : userBookings) {
                    if (!booking.getBookingDate().isBefore(LocalDate.now())) {
                        booking.setApartment(newApartment);
                        bookingRepository.save(booking);
                    }
                }

                targetUser.setApartment(newApartment);
            }
        }

        User updatedUser = userRepository.save(targetUser);
        return UserProfileResponse.from(updatedUser, bookingRepository.findByUser(updatedUser));
    }

    public void deleteUser(Long id, User currentUser) {
        User targetUser = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        if (targetUser.getBoardRole() == BoardRole.SUPER_ADMIN) {
            long superAdminCount = userRepository.countByBoardRole(BoardRole.SUPER_ADMIN);
            if (superAdminCount <= 1) {
                throw new IllegalStateException("Cannot delete/anonymize the last SUPER_ADMIN from the system.");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDate historyLimit = LocalDate.now().minusDays(7);

        List<Booking> userBookings = bookingRepository.findByUser(targetUser);
        for (Booking booking : userBookings) {
            if (booking.getBookingDate().isBefore(historyLimit)) {
                    bookingRepository.delete(booking);
            }
        }

        targetUser.setName("Previous resident");
        targetUser.setEmail("deleted_user_" + targetUser.getId() + "@anonymized.local");
        targetUser.setPassword("DELETED");
        targetUser.setParked(true);
        targetUser.setBoardRole(BoardRole.NONE);

        userRepository.save(targetUser);
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "Europe/Stockholm")
    @Transactional
    public void parkExpiredSubtenants() {
        LocalDate today = LocalDate.now(STOCKHOLM_ZONE);

        List<User> expiredSubtenants = userRepository
                .findByUserTypeAndParkedFalseAndLeaseEndDateIsNotNullAndLeaseEndDateBefore(
                        UserType.SUBTENANT,
                        today
                );

        if (expiredSubtenants.isEmpty()) {
            return;
        }

        for (User user : expiredSubtenants) {
            user.setParked(true);
        }

        userRepository.saveAll(expiredSubtenants);
        log.info("Auto-parked {} expired subtenant(s) before {}", expiredSubtenants.size(), today);
    }
}
