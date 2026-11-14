package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.BookingResponse;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.BookingRepository;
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

    public BookingService(BookingRepository bookingRepository,
                          ApartmentRepository apartmentRepository,
                          UserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.apartmentRepository = apartmentRepository;
        this.userRepository = userRepository;
    }

    public List<BookingResponse> getBookingsForUsers(String email, LocalDate date, Long apartmentId) {
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (!currentUser.isAdmin() && apartmentId != null) {
            throw new AccessDeniedException("Only administrators are allowed to filter by apartment ID");
        }

        List<Booking> rawBookings;

        if (date != null && apartmentId != null) {
            rawBookings = bookingRepository.findByBookingDateAndApartmentId(date, apartmentId);
        } else if (date != null) {
            rawBookings = bookingRepository.findByBookingDate(date);
        } else if (apartmentId != null) {
            rawBookings = bookingRepository.findByApartmentId(apartmentId);
        } else {
            rawBookings = bookingRepository.findAll();
        }

        return rawBookings.stream()
                .map(booking -> BookingResponse.from(booking,currentUser))
                .toList();
    }

    public Booking createBooking(LocalDate bookingDate, String timeSlot, Long apartmentId, Long userId) {
        User currentUser = userRepository.findById(userId)
                        .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + userId));

        if (!currentUser.getApartment().getId().equals(apartmentId)) {
            throw new AccessDeniedException("You can only create bookings for your own apartment.");
        }

        if (currentUser.isParked()) {
            throw new AccessDeniedException("Your account is currently parked. You cannot make bookings.");
        }

        validateBookingTime(bookingDate, timeSlot);

        Apartment apartment = currentUser.getApartment();

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        boolean isTimeSlotBooked = bookingRepository.existsByBookingDateAndTimeSlot(bookingDate, timeSlot);
        if (isTimeSlotBooked) {
            throw new IllegalStateException("This time slot is already booked on this date.");
        }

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

        Booking booking = new Booking(bookingDate, timeSlot, apartment, user);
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
    @Scheduled(cron = "0 0 * * * *")
    public void removeExpiredBookings() {
        LocalDateTime now = LocalDateTime.now();
        List<Booking> allBookings = bookingRepository.findAll();

        for (Booking booking : allBookings) {
            try {
                //timeSlot is for example "07:00"-"11:00" -> separate at "-"
                String[] parts = booking.getTimeSlot().split("-");
                if (parts.length == 2) {
                    String endTimeStr = parts[1].trim(); // picks out the endtime
                    LocalTime endTime = LocalTime.parse(endTimeStr);

                    LocalDateTime bookingEndDateTime = LocalDateTime.of(booking.getBookingDate(), endTime);

                    //if the current time has passed bookings endtime -> delete!
                    if (bookingEndDateTime.isBefore(now)) {
                        bookingRepository.delete(booking);
                    }
                }
            } catch (Exception e) {
                //fallback in case date is entirely passed (e.g. yesterday)
                if (booking.getBookingDate().isBefore(LocalDate.now())) {
                    bookingRepository.delete(booking);
                }
            }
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
}
