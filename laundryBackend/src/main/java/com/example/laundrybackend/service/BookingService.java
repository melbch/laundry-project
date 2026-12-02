package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.BookingResponse;
import com.example.laundrybackend.dto.BookingWatchRequest;
import com.example.laundrybackend.dto.BookingWatchResponse;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.*;
import com.example.laundrybackend.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.time.Duration;
import java.util.Objects;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

@Service
@Slf4j
public class BookingService {

    private final BookingRepository bookingRepository;
    private final ApartmentRepository apartmentRepository;
    private final UserRepository userRepository;
    private final LaundryRoomRepository laundryRoomRepository;
    private final BookingWatchRepository bookingWatchRepository;
    private final NotificationService notificationService;

    public BookingService(BookingRepository bookingRepository,
                          ApartmentRepository apartmentRepository,
                          UserRepository userRepository,
                          LaundryRoomRepository laundryRoomRepository,
                          BookingWatchRepository bookingWatchRepository,
                          NotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.apartmentRepository = apartmentRepository;
        this.userRepository = userRepository;
        this.laundryRoomRepository = laundryRoomRepository;
        this.bookingWatchRepository = bookingWatchRepository;
        this.notificationService = notificationService;
    }

    public BookingWatchResponse toWatchResponse(BookingWatch watch) {
        return new BookingWatchResponse(
                watch.getId(),
                watch.getLaundryRoom().getId(),
                watch.getLaundryRoom().getName(),
                watch.getBookingDate(),
                watch.getTimeSlot()
        );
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
            rawBookings = bookingRepository.findAll();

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
        LocalDateTime now = LocalDateTime.now();

        return rawBookings.stream()
                .filter(b -> !b.getBookingDate().isBefore(historyLimit))
                .filter(b -> {
                    LocalDateTime endTime = LocalDateTime.of(b.getBookingDate(), getEndTime(b.getTimeSlot()));
                    return endTime.isAfter(now);
                })
                .map(booking -> BookingResponse.from(booking, currentUser))
                .toList();
    }

    public List<BookingResponse> getBookingHistoryForUsers(String email, LocalDate date) {
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        if (!currentUser.isAdmin()) {
            throw new AccessDeniedException("Only administrators are allowed to view booking history.");
        }

        List<Booking> rawBookings = bookingRepository.findAll();

        LocalDate historyLimit = LocalDate.now().minusDays(7);
        LocalDateTime now = LocalDateTime.now();

        return rawBookings.stream()
                .filter(b -> !b.getBookingDate().isBefore(historyLimit))
                .filter(b -> {
                    LocalDateTime endTime = LocalDateTime.of(b.getBookingDate(), getEndTime(b.getTimeSlot()));
                    return endTime.isBefore(now);
                })
                .filter(b -> date == null || b.getBookingDate().equals(date))
                .map(booking -> BookingResponse.from(booking, currentUser))
                .toList();
    }

    public List<BookingWatchResponse> getWatchesForUser(User currentUser) {
        return bookingWatchRepository.findAll().stream()
                .filter(w -> w.getUser().getId().equals(currentUser.getId()))
                .map(this::toWatchResponse)
                .toList();
    }

    @Transactional
    public Booking createBooking(LocalDate bookingDate, String timeSlot, Long apartmentId, Long userId, Long laundryRoomId) {
        User currentUser = userRepository.findById(userId)
                        .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (!currentUser.getApartment().getId().equals(apartmentId)) {
            throw new AccessDeniedException("You can only create bookings for your own apartment.");
        }

        if (currentUser.isParked()) {
            throw new AccessDeniedException("Your account is currently parked. You cannot make bookings.");
        }

        if (currentUser.isLeaseExpired(LocalDate.now())) {
            throw new AccessDeniedException("Your subtenant lease has expired. Your account is unavailable for new bookings.");
        }

        if (currentUser.getUserType() == UserType.SUBTENANT
                && currentUser.getLeaseEndDate() != null
                && bookingDate != null
                && bookingDate.isAfter(currentUser.getLeaseEndDate())) {
            throw new AccessDeniedException("You cannot book a date after your subtenant lease ends (" + currentUser.getLeaseEndDate() + ").");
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
            LocalDateTime now = LocalDateTime.now();

            if (currentUser.getUserType() == UserType.SUBTENANT) {
                //subtenant has their own active booking regardless of apartment's other bookings
                //check if subtenant already has active future booking
                List<Booking> userBookings = bookingRepository.findByUser(currentUser);

                boolean subtenantHasActiveBooking = userBookings.stream()
                        .filter(b -> !b.getBookingDate().isBefore(LocalDate.now()))
                        .anyMatch(b -> {
                            LocalDateTime endTime = LocalDateTime.of(b.getBookingDate(), getEndTime(b.getTimeSlot()));
                            return endTime.isAfter(now);
                        });

                if (subtenantHasActiveBooking) {
                    throw new IllegalStateException("Subtenant already has an active future booking.");
                }
            } else {
                // ordinary resident: apartment can only have one active booking amongst its residents
                List<Booking> apartmentBookings = bookingRepository.findByApartmentId(apartmentId);

                boolean apartmentHasResidentBooking = apartmentBookings.stream()
                        .filter(b -> b.getUser().getUserType() == UserType.RESIDENT)
                        .filter(b -> !b.getBookingDate().isBefore(LocalDate.now()))
                        .anyMatch(b -> {
                            LocalDateTime endTime = LocalDateTime.of(b.getBookingDate(), getEndTime(b.getTimeSlot()));
                            return endTime.isAfter(now);
                        });

                if (apartmentHasResidentBooking) {
                    throw new IllegalStateException("Apartment already has an active booking by a resident.");
                }
            }
        }

        Booking booking = new Booking(bookingDate, timeSlot, currentUser.getApartment(), currentUser, room);
        Booking savedBooking = bookingRepository.saveAndFlush(booking);
        notificationService.notifyScheduleUpdated(room.getId());
        return savedBooking;
    }

    public BookingWatch createBookingWatch(BookingWatchRequest request, User currentUser) {
        LaundryRoom laundryRoom = laundryRoomRepository.findById(request.laundryRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("Laundry room not found with id: " + request.laundryRoomId()));

        TimeRange requestedRange = TimeRange.parse(request.timeSlot(), getEndTime(request.timeSlot()));

        List<Booking> bookingsOnDate = bookingRepository.findAll().stream()
                .filter(b -> b.getLaundryRoom().getId().equals(laundryRoom.getId()))
                .filter(b -> b.getBookingDate().equals(request.bookingDate()))
                .toList();

        List<Booking> overlappingBookings = bookingsOnDate.stream()
                .filter(b -> TimeRange.parse(b.getTimeSlot(), getEndTime(b.getTimeSlot())).overlaps(requestedRange))
                .toList();

        if (overlappingBookings.isEmpty()) {
            throw new IllegalArgumentException("This time slot is already available. You can book it directly!");
        }

        boolean ownsBooking = overlappingBookings.stream()
                .anyMatch(b -> b.getUser().getId().equals(currentUser.getId()));
        if (ownsBooking) {
            throw new IllegalArgumentException("You cannot watch your own active booking.");
        }

        boolean alreadyWatching = bookingWatchRepository.existsByUserAndLaundryRoomAndBookingDateAndTimeSlot(
                currentUser, laundryRoom, request.bookingDate(), request.timeSlot()
        );
        if (alreadyWatching) {
            throw new IllegalArgumentException("You are already watching this time slot.");
        }

        BookingWatch watch = new BookingWatch(currentUser, laundryRoom, request.bookingDate(), request.timeSlot());
        return bookingWatchRepository.save(watch);
    }

    @Transactional
    public void deleteBookingWatch(Long watchId, User currentUser) {
        BookingWatch watch = bookingWatchRepository.findById(watchId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking watch not found with id: " + watchId));

        boolean isOwner = watch.getUser().getId().equals(currentUser.getId());
        if (!isOwner && !currentUser.isAdmin()) {
            throw new AccessDeniedException("You do not have permission to delete this booking watch.");
        }

        bookingWatchRepository.delete(watch);
    }

    @Transactional
    public Booking updateBooking(Long id, LocalDate newDate, String newTimeSlot, User currentUser) {
        Booking existingBooking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));

        boolean isOwner = existingBooking.getUser().getId().equals(currentUser.getId());

        boolean isSameHousehold = existingBooking.getApartment() != null
                && currentUser.getApartment() != null
                && Objects.equals(existingBooking.getApartment().getId(), currentUser.getApartment().getId())
                && existingBooking.getUser().getUserType() != UserType.SUBTENANT
                && currentUser.getUserType() != UserType.SUBTENANT;

        if (!currentUser.isAdmin() && !isOwner && !isSameHousehold) {
            throw new AccessDeniedException("You do not have permission to update this booking.");
        }

        validateBookingTime(newDate, newTimeSlot);

        LaundryRoom room = existingBooking.getLaundryRoom();
        LocalDate oldDate = existingBooking.getBookingDate();
        String oldTimeSlot = existingBooking.getTimeSlot();

        TimeRange newRange = TimeRange.parse(newTimeSlot, getEndTime(newTimeSlot));
        boolean conflictsWithAnotherBooking = bookingRepository.findAll().stream()
                .filter(b -> !b.getId().equals(id))
                .filter(b -> b.getLaundryRoom().getId().equals(room.getId()))
                .filter(b -> b.getBookingDate().equals(newDate))
                .anyMatch(b -> TimeRange.parse(b.getTimeSlot(), getEndTime(b.getTimeSlot())).overlaps(newRange));

        if (conflictsWithAnotherBooking) {
            throw new IllegalStateException("This time slot is already booked on this date.");
        }

        existingBooking.setBookingDate(newDate);
        existingBooking.setTimeSlot(newTimeSlot);
        Booking savedBooking = bookingRepository.save(existingBooking);

        if (!oldDate.equals(newDate) || !oldTimeSlot.equals(newTimeSlot)) {
            triggerWatchesAndRoomNotification(room, oldDate, oldTimeSlot, currentUser.getId());
        }

        return savedBooking;
    }

    @Transactional
    public void deleteBooking(Long id, User currentUser) {
        Booking existingBooking = bookingRepository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id: " + id));

        boolean isOwner = existingBooking.getUser().getId().equals(currentUser.getId());

        boolean isSameHousehold = existingBooking.getApartment() != null
                && currentUser.getApartment() != null
                && Objects.equals(existingBooking.getApartment().getId(), currentUser.getApartment().getId())
                && existingBooking.getUser().getUserType() != UserType.SUBTENANT
                && currentUser.getUserType() != UserType.SUBTENANT;

        if (!currentUser.isAdmin() && !isOwner && !isSameHousehold) {
            throw new AccessDeniedException("You do not have permission to delete this booking.");
        }

        LaundryRoom room = existingBooking.getLaundryRoom();
        LocalDate date = existingBooking.getBookingDate();
        String timeSlot = existingBooking.getTimeSlot();

        bookingRepository.delete(existingBooking);
        triggerWatchesAndRoomNotification(room, date, timeSlot, currentUser.getId());
    }

    private void triggerWatchesAndRoomNotification(LaundryRoom room, LocalDate date, String releasedTimeSlot, Long actorUserId) {
        TimeRange releasedRange = TimeRange.parse(releasedTimeSlot, getEndTime(releasedTimeSlot));

        List<BookingWatch> matchingWatches = bookingWatchRepository.findAll().stream()
                .filter(w -> w.getLaundryRoom().getId().equals(room.getId()))
                .filter(w -> w.getBookingDate().equals(date))
                .filter(w -> TimeRange.parse(w.getTimeSlot(), getEndTime(w.getTimeSlot())).overlaps(releasedRange))
                .toList();

        if (!matchingWatches.isEmpty()) {
            for (BookingWatch watch : matchingWatches) {
                log.info("NOTICE FOR USER {}: Time slot {} for Laundry Room {} on {} has become available!",
                        watch.getUser().getEmail(), watch.getTimeSlot(), room.getName(), date);
                notificationService.notifyBookingWatchers(watch);
            }

            bookingWatchRepository.deleteAll(matchingWatches);
        }

        notificationService.notifyGeneralRoomActivity(room.getId(), date, releasedTimeSlot, room.getName(), actorUserId);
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

            if (bookingDate.isEqual(today)) {
                LocalTime currentHour = LocalTime.now().withMinute(0).withSecond(0).withNano(0);

                if (startTime.isBefore(currentHour)) {
                    throw new IllegalArgumentException("Cannot book a time slot that belongs to a past hour.");
                }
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

    private LocalTime getEndTime(String timeSlot) {
        String[] parts = timeSlot.split("-");
        return LocalTime.parse(parts[1].trim());
    }

    private record TimeRange(LocalTime start, LocalTime end) {
        static TimeRange parse(String timeSlot, LocalTime endTime) {
            String[] parts = timeSlot.split("-");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid time slot format. Use HH:mm-HH:mm");
            }
            LocalTime startTime = LocalTime.parse(parts[0].trim());
            return new TimeRange(startTime, endTime);
        }

        boolean overlaps (TimeRange other) {
            return this.start.isBefore(other.end) && this.end.isAfter(other.start);
        }
    }
}
