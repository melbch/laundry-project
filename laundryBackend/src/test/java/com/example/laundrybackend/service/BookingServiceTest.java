package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.BookingWatchRequest;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.*;
import com.example.laundrybackend.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.awt.print.Book;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private ApartmentRepository apartmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private LaundryRoomRepository laundryRoomRepository;

    @Mock
    private BookingWatchRepository bookingWatchRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private BookingService bookingService;

    @Test
    void shouldThrowExceptionWhenBookingInPast() {
        LocalDate pastDate = LocalDate.now().minusDays(1);
        String timeSlot = "08:00-12:00";
        Long apartmentId = 1L;
        Long userId = 1L;
        Long laundryRoomId = 1L;

        Apartment apartment = new Apartment();
        apartment.setId(apartmentId);
        User user = new User();
        user.setId(userId);
        user.setApartment(apartment);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        LaundryRoom room = new LaundryRoom();
        room.setActive(true);
        when(laundryRoomRepository.findById(laundryRoomId)).thenReturn(Optional.of(room));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(pastDate, timeSlot, apartmentId, userId, laundryRoomId)
        );

        assertEquals("Cannot book a time slot in the past.", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenPassExceedsFourHours() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "08:00-13:00"; //error because booking is 5 hours (too long)
        Long apartmentId = 1L;
        Long userId = 1L;
        Long laundryRoomId = 1L;

        Apartment apartment = new Apartment();
        apartment.setId(apartmentId);
        User user = new User();
        user.setId(userId);
        user.setApartment(apartment);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        LaundryRoom room = new LaundryRoom();
        room.setActive(true);
        when(laundryRoomRepository.findById(laundryRoomId)).thenReturn(Optional.of(room));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, apartmentId, userId, laundryRoomId)
        );

        assertEquals("A booking cannot exceed 4 hours.", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenOutsideOpeningHours() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "05:00-09:00"; //error because booking starts before 07:00
        Long apartmentId = 1L;
        Long userId = 1L;
        Long laundryRoomId = 1L;

        Apartment apartment = new Apartment();
        apartment.setId(apartmentId);
        User user = new User();
        user.setId(userId);
        user.setApartment(apartment);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        LaundryRoom room = new LaundryRoom();
        room.setActive(true);
        when(laundryRoomRepository.findById(laundryRoomId)).thenReturn(Optional.of(room));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, apartmentId, userId, laundryRoomId)
        );

        assertEquals("Bookings are only allowed between 07:00 and 23:00.", exception.getMessage());
    }

    @Test
    void shouldThrowAccessDeniedWhenBookingForOtherApartment() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "08:00-12:00";
        Long otherApartmentId = 99L;
        Long userId = 1L;
        Long laundryRoomId = 1L;

        Apartment userApartment = new Apartment();
        userApartment.setId(1L);

        User user = new User();
        user.setId(userId);
        user.setApartment(userApartment);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, otherApartmentId, userId, laundryRoomId)
        );

        assertEquals("You can only create bookings for your own apartment.", exception.getMessage());
        verifyNoInteractions(bookingRepository);
    }

    @Test
    void shouldCreateBookingSuccessfully() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "08:00-12:00";
        Long apartmentId = 1L;
        Long userId = 1L;
        Long laundryRoomId = 1L;

        Apartment apartment = new Apartment();
        apartment.setId(apartmentId);

        User user = new User();
        user.setId(userId);
        user.setUserType(UserType.RESIDENT); //set UserType so that correct if-branch runs
        user.setApartment(apartment);

        LaundryRoom room = new LaundryRoom();
        room.setId(laundryRoomId);
        room.setActive(true);
        room.setType(LaundryRoomType.ORDINARY);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(laundryRoomRepository.findById(laundryRoomId)).thenReturn(Optional.of(room));

        when(bookingRepository.existsByBookingDateAndTimeSlotAndLaundryRoomId(eq(futureDate), eq(timeSlot), eq(laundryRoomId))).thenReturn(false);

        when(bookingRepository.findByApartmentId(apartmentId)).thenReturn(List.of());
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Booking createdBooking = bookingService.createBooking(futureDate, timeSlot, apartmentId, userId, laundryRoomId);

        assertNotNull(createdBooking);
        assertEquals(futureDate, createdBooking.getBookingDate());
        assertEquals(timeSlot, createdBooking.getTimeSlot());
        assertEquals(user, createdBooking.getUser());

        //verify that save was called
        verify(bookingRepository, times(1)).saveAndFlush(any(Booking.class));
    }

    @Test
    void shouldUpdateBookingSuccessfully() {
        Long bookingId = 1L;
        LocalDate futureDate = LocalDate.now().plusDays(2);
        String newTimeSlot = "12:00-16:00";

        Apartment apartment = new Apartment();
        apartment.setId(1L);

        LaundryRoom room = new LaundryRoom();
        room.setId(1L);

        User user = new User();
        user.setId(1L);
        user.setApartment(apartment);
        user.setUserType(UserType.RESIDENT);

        Booking existingBooking = new Booking();
        existingBooking.setId(bookingId);
        existingBooking.setBookingDate(LocalDate.now().plusDays(1));
        existingBooking.setTimeSlot("08:00-12:00");
        existingBooking.setLaundryRoom(room);
        existingBooking.setApartment(apartment);
        existingBooking.setUser(user);

        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(existingBooking));
        when(bookingRepository.findAll()).thenReturn(List.of(existingBooking));
        when(bookingRepository.findAll()).thenReturn(List.of());
        when(bookingRepository.save(any(Booking.class))).thenReturn(existingBooking);

        Booking updatedBooking = bookingService.updateBooking(bookingId, futureDate, newTimeSlot, user);

        assertNotNull(updatedBooking);
        assertEquals(futureDate, updatedBooking.getBookingDate());
        assertEquals(newTimeSlot, updatedBooking.getTimeSlot());
        verify(bookingRepository, times(1)).save(existingBooking);
    }

    @Test
    void shouldThrowExceptionWhenBookingNotFoundOnUpdate() {
        Long nonExistentId = 99L;
        LocalDate futureDate = LocalDate.now().plusDays(1);
        User user = new User();

        when(bookingRepository.findById(nonExistentId)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.updateBooking(nonExistentId, futureDate, "08:00-12:00", user)
        );

        assertEquals("Booking not found with id: 99", exception.getMessage());
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void shouldThrowExceptionWhenTimeSlotIsAlreadyBookedBySomeoneElse() {
        Long bookingId = 1L;
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String takenTimeSlot = "08:00-12:00";

        Apartment apartment = new Apartment();
        apartment.setId(1L);

        LaundryRoom room = new LaundryRoom();
        room.setId(1L);

        User user = new User();
        user.setId(1L);
        user.setApartment(apartment);
        user.setUserType(UserType.RESIDENT);

        Booking existingBooking = new Booking();
        existingBooking.setId(bookingId);
        existingBooking.setBookingDate(LocalDate.now().plusDays(2));
        existingBooking.setTimeSlot("10:00-11:00");
        existingBooking.setLaundryRoom(room);
        existingBooking.setUser(user);
        existingBooking.setApartment(apartment);

        Booking conflictingBooking = new Booking();
        conflictingBooking.setId(2L); //another ID (someone else has booked that time slot)
        conflictingBooking.setBookingDate(futureDate);
        conflictingBooking.setTimeSlot(takenTimeSlot);
        conflictingBooking.setLaundryRoom(room);

        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(existingBooking));
        when(bookingRepository.findAll()).thenReturn(List.of(existingBooking, conflictingBooking));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.updateBooking(bookingId, futureDate, takenTimeSlot, user)
        );

        assertEquals("This time slot is already booked on this date.", exception.getMessage());
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void shouldThrowAccessDeniedWhenUserIsParked() {
        LocalDate futureDate = LocalDate.now().minusDays(1);
        String timeSlot = "08:00-12:00";
        Long apartmentId = 1L;
        Long userId = 1L;
        Long laundryRoomId = 1L;

        Apartment apartment = new Apartment();
        apartment.setId(apartmentId);

        User user = new User();
        user.setId(userId);
        user.setApartment(apartment);
        user.setParked(true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, apartmentId, userId, laundryRoomId)
        );

        assertEquals("Your account is currently parked. You cannot make bookings.", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenEmergencyBookingIsNotToday() {
        LocalDate futureDate = LocalDate.now().minusDays(1);
        String timeSlot = "08:00-12:00";
        Long apartmentId = 1L;
        Long userId = 1L;
        Long laundryRoomId = 2L;

        Apartment apartment = new Apartment();
        apartment.setId(apartmentId);

        User user = new User();
        user.setId(userId);
        user.setApartment(apartment);

        LaundryRoom emergencyRoom = new LaundryRoom();
        emergencyRoom.setId(laundryRoomId);
        emergencyRoom.setActive(true);
        emergencyRoom.setType(LaundryRoomType.EMERGENCY);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(laundryRoomRepository.findById(laundryRoomId)).thenReturn(Optional.of(emergencyRoom));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, apartmentId, userId, laundryRoomId)
        );

        assertEquals("The emergency laundry room cannot be booked in advance. Only immediate same-day bookings are allowed.", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenSubtenantAlreadyHasActiveBooking() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "08:00-12:00";
        Long apartmentId = 1L;
        Long userId = 1L;
        Long laundryRoomId = 2L;

        Apartment apartment = new Apartment();
        apartment.setId(apartmentId);

        User subtenant = new User();
        subtenant.setId(userId);
        subtenant.setUserType(UserType.SUBTENANT);
        subtenant.setApartment(apartment);

        LaundryRoom room = new LaundryRoom();
        room.setId(laundryRoomId);
        room.setActive(true);
        room.setType(LaundryRoomType.ORDINARY);

        when(userRepository.findById(userId)).thenReturn(Optional.of(subtenant));
        when(laundryRoomRepository.findById(laundryRoomId)).thenReturn(Optional.of(room));

        Booking existingBooking = new Booking(futureDate, "13:00-17:00", apartment, subtenant, room);
        when(bookingRepository.findByUser(subtenant)).thenReturn(List.of(existingBooking));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, apartmentId, userId, laundryRoomId)
        );

        assertEquals("Subtenant already has an active future booking.", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenWatchingAvailableTimeSlot() {
        LocalDate futureDate = LocalDate.now().minusDays(1);
        String timeSlot = "08:00-12:00";
        Long laundryRoomId = 2L;

        User user = new User();
        user.setId(1L);

        LaundryRoom room = new LaundryRoom();
        room.setId(laundryRoomId);

        BookingWatchRequest request = new BookingWatchRequest(laundryRoomId, futureDate, timeSlot);

        when(laundryRoomRepository.findById(laundryRoomId)).thenReturn(Optional.of(room));
        when(bookingRepository.findAll()).thenReturn(List.of());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBookingWatch(request, user)
        );

        assertEquals("This time slot is already available. You can book it directly!", exception.getMessage());
    }
}
