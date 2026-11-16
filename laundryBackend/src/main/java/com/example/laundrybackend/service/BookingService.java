package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.BookingResponse;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.*;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.BookingRepository;
import com.example.laundrybackend.repository.LaundryRoomRepository;
import com.example.laundrybackend.repository.UserRepository;
import org.springframework.stereotype.Service;


import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.time.Duration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final ApartmentRepository apartmentRepository;
    private final UserRepository userRepository;
    private final LaundryRoomRepository laundryRoomRepository;

    public BookingService(BookingRepository bookingRepository,
                          ApartmentRepository apartmentRepository,
                          UserRepository userRepository,
                          LaundryRoomRepository laundryRoomRepository) {
        this.bookingRepository = bookingRepository;
        this.apartmentRepository = apartmentRepository;
        this.userRepository = userRepository;
        this.laundryRoomRepository = laundryRoomRepository;
    }

    public List<BookingResponse> getBookingsForUsers(String email, LocalDate date, Long apartmentId, Long laundryRoomId) {
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (!currentUser.isAdmin() && apartmentId != null) {
            throw new AccessDeniedException("Only administrators are allowed to filter by apartment ID");
        }

        List<Booking> rawBookings;

        if (currentUser.isAdmin()) {
            if (date != null && apartmentId != null && laundryRoomId != null) {
                rawBookings = bookingRepository.findByBookingDateAndApartmentIdAndLaundryRoomId(date, apartmentId, laundryRoomId);
            } else if (date != null && apartmentId != null) {
                rawBookings = bookingRepository.findByBookingDateAndApartmentId(date, apartmentId);
            } else if (date != null && laundryRoomId != null) {
                rawBookings = bookingRepository.findByBookingDateAndLaundryRoomId(date, laundryRoomId);
            } else if (apartmentId != null && laundryRoomId != null) {
                rawBookings = bookingRepository.findByApartmentIdAndLaundryRoomId(apartmentId, laundryRoomId);
            } else if (date != null) {
                rawBookings = bookingRepository.findByBookingDate(date);
            } else if (apartmentId != null) {
                rawBookings = bookingRepository.findByApartmentId(apartmentId);
            } else if (laundryRoomId != null) {
                rawBookings = bookingRepository.findByLaundryRoomId(laundryRoomId);
            } else {
                rawBookings = bookingRepository.findAll();
            }
        } else {
            rawBookings = bookingRepository.findByUser(currentUser);
            if (date != null) {
                rawBookings = rawBookings.stream()
                        .filter(b -> b.getBookingDate().equals(date))
                        .toList();
            }
            if (laundryRoomId != null) {
                rawBookings = rawBookings.stream()
                        .filter(b -> b.getLaundryRoom().getId().equals(laundryRoomId))
                        .toList();
            }
        }

        LocalDate historyLimit = LocalDate.now().minusDays(7);

        return rawBookings.stream()
                .filter(b -> !b.getBookingDate().isBefore(historyLimit))
                .map(booking -> BookingResponse.from(booking, currentUser))
                .toList();
    }

    public Booking createBooking(LocalDate bookingDate, String timeSlot, Long apartmentId, Long userId, Long laundryRoomId) {
        User currentUser = userRepository.findById(userId)
                        .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + userId));

        if (!currentUser.getApartment().getId().equals(apartmentId)) {
            throw new AccessDeniedException("You can only create bookings for your own apartment.");
        }

        if (currentUser.isParked()) {
            throw new AccessDeniedException("Your account is currently parked. You cannot make bookings.");
        }

        LaundryRoom room = laundryRoomRepository.findById(laundryRoomId)
                        .orElseThrow(() -> new ResourceNotFoundException("Laundry room not found with id: " + laundryRoomId));

        if (!room.isActive()) {
            throw new IllegalStateException("This laundry room is currently closed for maintenance.");
        }

        if (room.getType() == LaundryRoomType.EMERGENCY) {
            validateEmergencyBooking(bookingDate, timeSlot);
        } else {
            validateBookingTime(bookingDate, timeSlot);
        }

        boolean isTimeSlotBooked = bookingRepository.existsByBookingDateAndTimeSlotAndLaundryRoomId(
                bookingDate, timeSlot, laundryRoomId);
        if (isTimeSlotBooked) {
            throw new IllegalStateException("This time slot is already booked in " + room.getName() + ".");
        }

        Apartment apartment = currentUser.getApartment();

        if (room.getType() == LaundryRoomType.EMERGENCY) {
            List<Booking> apartmentBookingsOnDate = bookingRepository.findByBookingDateAndApartmentId(bookingDate, apartmentId);
            boolean apartmentHasConflictingOrdinaryBooking = apartmentBookingsOnDate.stream()
                    .anyMatch(b -> b.getLaundryRoom().getType() == LaundryRoomType.ORDINARY && b.getTimeSlot().equals(timeSlot));

            if (apartmentHasConflictingOrdinaryBooking) {
                throw new IllegalStateException("You cannot book the emergency laundry room while you have an active ordinary laundry booking at this time.");
            }
        } else {
            if (currentUser.getUserType() == UserType.SUBTENANT) {
                //subtenant has their own active booking regardless of apartment's other bookings
                //check if subtenant already has active future booking
                boolean subtenantHasActiveBooking = bookingRepository.existsByUserIdAndBookingDateGreaterThanEqual(
                        userId, LocalDate.now());
                if (subtenantHasActiveBooking) {
                    throw new IllegalStateException("Subtenant already has an active future booking.");
                }
            } else {
                // ordinary resident: apartment can only have one active booking amongst its residents
                boolean apartmentHasResidentBooking = bookingRepository.existsByApartmentIdAndUserUserTypeAndBookingDateGreaterThanEqual(
                        apartmentId, UserType.RESIDENT, LocalDate.now());
                if (apartmentHasResidentBooking) {
                    throw new IllegalStateException("Apartment already has an active booking by a resident.");
                }
            }
        }

        Booking booking = new Booking(bookingDate, timeSlot, currentUser.getApartment(), currentUser, room);
        return bookingRepository.save(booking);
    }

    public Booking updateBooking(Long id, LocalDate newDate, String newTimeSlot, User currentUser) {
        Booking existingBooking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));

        boolean isOwner = existingBooking.getUser().getId().equals(currentUser.getId());

        boolean isSameHousehold = existingBooking.getApartment().getId().equals(currentUser.getApartment().getId())
                && existingBooking.getUser().getUserType() != UserType.SUBTENANT
                && currentUser.getUserType() != UserType.SUBTENANT;

        if (!currentUser.isAdmin() && !isOwner && !isSameHousehold) {
            throw new AccessDeniedException("You do not have permission to update this booking.");
        }

        validateBookingTime(newDate, newTimeSlot);

        bookingRepository.findByBookingDateAndTimeSlot(newDate, newTimeSlot)
                .ifPresent(conflictingBooking -> {
                    if (!conflictingBooking.getId().equals(id)) {
                        throw new IllegalStateException("This time slot is already booked on this date.");
                    }
                });

        existingBooking.setBookingDate(newDate);
        existingBooking.setTimeSlot(newTimeSlot);

        return bookingRepository.save(existingBooking);
    }

    public void deleteBooking(Long id, User currentUser) {
        Booking existingBooking = bookingRepository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));

        boolean isOwner = existingBooking.getUser().getId().equals(currentUser.getId());

        boolean isSameHousehold = existingBooking.getApartment().getId().equals(currentUser.getApartment().getId())
                && existingBooking.getUser().getUserType() != UserType.SUBTENANT
                && currentUser.getUserType() != UserType.SUBTENANT;

        if (!currentUser.isAdmin() && !isOwner && !isSameHousehold) {
            throw new AccessDeniedException("You do not have permission to delete this booking.");
        }

        bookingRepository.delete(existingBooking);
    }

    @Transactional
    @Scheduled(cron = "0 0 3 * * *")
    public void removeExpiredBookings() {
        LocalDate retentionLimit = LocalDate.now().minusDays(7);
        List<Booking> oldBookings = bookingRepository.findByBookingDateBefore(retentionLimit);

        if (!oldBookings.isEmpty()) {
            bookingRepository.deleteAll(oldBookings);
            System.out.println("GDPR clean.up: Deleted " + oldBookings.size() + " bookings older than " + retentionLimit);
        }
    }

    private void validateBookingTime(LocalDate bookingDate, String timeSlot) {
        LocalDate today = LocalDate.now();

        if (bookingDate.isBefore(today)) {
            throw new IllegalArgumentException("Cannot book a time slot in the past.");
        }

        try {
            String[] parts = timeSlot.split("-");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid time slot format. Use HH:mm-HH:mm");
            }

            LocalTime startTime = LocalTime.parse(parts[0].trim());
            LocalTime endTime = LocalTime.parse(parts[1].trim());

            if (bookingDate.isEqual(today) && endTime.isBefore(LocalTime.now())) {
                throw new IllegalArgumentException("Cannot book a time slot that has already ended today.");
            }

            if (startTime.getMinute() != 0 || endTime.getMinute() != 0) {
                throw new IllegalArgumentException("Bookings must start and end on full hours (e.g., 07:00-11:00).");
            }

            if (!endTime.isAfter(startTime)) {
                throw new IllegalArgumentException("End time must be after start time.");
            }

            long minutes = Duration.between(startTime, endTime).toMinutes();
            if (minutes > 240) {
                throw new IllegalArgumentException("A booking cannot exceed 4 hours.");
            }

            LocalTime openingTime = LocalTime.of(7, 0);
            LocalTime closingTime = LocalTime.of(23, 0);

            if (startTime.isBefore(openingTime) || endTime.isAfter(closingTime)) {
                throw new IllegalArgumentException("Bookings are only allowed between 07:00 and 23:00.");
            }

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid time slot format. Use HH:mm-HH-mm");
        }
    }

    private void validateEmergencyBooking(LocalDate bookingDate, String timeSlot) {
        LocalDate today = LocalDate.now();
        if (!bookingDate.isEqual(today)) {
            throw new IllegalArgumentException("The emergency laundry room cannot be booked in advance. Only immediate same-day bookings are allowed.");
        }

        try {
            String[] parts = timeSlot.split("-");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid time slot format. Use HH:mm-HH:mm");
            }

            LocalTime startTime = LocalTime.parse(parts[0].trim());
            LocalTime endTime = LocalTime.parse(parts[1].trim());
            LocalTime now = LocalTime.now();

            if (startTime.getHour() != now.getHour()) {
                throw new IllegalArgumentException("Emergency laundry room bookings must start immediately (within the current hour).");
            }

            if (!endTime.isAfter(startTime)) {
                throw new IllegalArgumentException("End time must be after start time.");
            }

            long minutes = Duration.between(startTime, endTime).toMinutes();
            if (minutes != 60) {
                throw new IllegalArgumentException("An emergency booking must be exactly 1 hour long.");
            }

            LocalTime openingTime = LocalTime.of(7, 0);
            LocalTime closingTime = LocalTime.of(23, 0);
            if (startTime.isBefore(openingTime) || endTime.isAfter(closingTime)) {
                throw new IllegalArgumentException("Bookings are only allowed between 07:00 and 23:00.");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid time slot format. Use HH:mm-HH:mm");
        }
    }
}
