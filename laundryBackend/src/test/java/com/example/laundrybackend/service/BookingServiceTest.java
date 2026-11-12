package com.example.laundrybackend.service;

import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.BookingRepository;
import com.example.laundrybackend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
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

    @InjectMocks
    private BookingService bookingService;

    @Test
    void shouldThrowExceptionWhenBookingInPast() {
        LocalDate pastDate = LocalDate.now().minusDays(1);
        String timeSlot = "08:00-12:00";
        Long apartmentId = 1L;
        Long userId = 1L;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(pastDate, timeSlot, apartmentId, userId)
        );

        assertEquals("Cannot book a time slot in the past.", exception.getMessage());
        //verify that database was never called because validation stopped it directly
        verifyNoInteractions(bookingRepository);
    }

    @Test
    void shouldThrowExceptionWhenPassExceedsFourHours() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "08:00-13:00"; //error because booking is 5 hours (too long)
        Long apartmentId = 1L;
        Long userId = 1L;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, apartmentId, userId)
        );

        assertEquals("A booking cannot exceed 4 hours.", exception.getMessage());
    }

    @Test
    void shouldThrowExceptionWhenOutsideOpeningHours() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "05:00-09:00"; //error because booking starts before 07:00
        Long apartmentId = 1L;
        Long userId = 1L;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, apartmentId, userId)
        );

        assertEquals("Bookings are only allowed between 07:00 and 23:00.", exception.getMessage());
    }

    @Test
    void shouldThrowResourceNotFoundWhenApartmentDoesNotExist() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "08:00-12:00";
        Long apartmentId = 99L;
        Long userId = 1L;

        //mock that user exists men apartment is missing
        User user = new User();
        user.setId(userId);
        user.setUserType(UserType.RESIDENT);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        when(apartmentRepository.findById(apartmentId)).thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.createBooking(futureDate, timeSlot, apartmentId, userId)
        );

        assertEquals("Apartment not found with id: 99", exception.getMessage());
    }

    @Test
    void shouldCreateBookingSuccessfully() {
        LocalDate futureDate = LocalDate.now().plusDays(1);
        String timeSlot = "08:00-12:00";
        Long apartmentId = 1L;
        Long userId = 1L;

        Apartment apartment = new Apartment();
        apartment.setId(apartmentId);

        User user = new User();
        user.setId(userId);
        user.setUserType(UserType.RESIDENT); //set UserType so that correct if-branch runs

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(apartmentRepository.findById(apartmentId)).thenReturn(Optional.of(apartment));

        when(bookingRepository.existsByApartmentIdAndUserUserTypeAndBookingDateGreaterThanEqual(
                eq(apartmentId), eq(UserType.RESIDENT), any())).thenReturn(false);
        when(bookingRepository.existsByBookingDateAndTimeSlot(futureDate, timeSlot)).thenReturn(false);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Booking createdBooking = bookingService.createBooking(futureDate, timeSlot, apartmentId, userId);

        assertNotNull(createdBooking);
        assertEquals(futureDate, createdBooking.getBookingDate());
        assertEquals(timeSlot, createdBooking.getTimeSlot());
        assertEquals(user, createdBooking.getUser());

        //verify that save was called
        verify(bookingRepository, times(1)).save(any(Booking.class));
    }

    @Test
    void shouldUpdateBookingSuccessfully() {
        Long bookingId = 1L;
        LocalDate futureDate = LocalDate.now().plusDays(2);
        String newTimeSlot = "12:00-16:00";

        Apartment apartment = new Apartment();
        apartment.setId(1L);

        User user = new User();
        user.setId(1L);
        user.setApartment(apartment);
        user.setUserType(UserType.RESIDENT);

        Booking existingBooking = new Booking();
        existingBooking.setId(bookingId);
        existingBooking.setBookingDate(LocalDate.now().plusDays(1));
        existingBooking.setTimeSlot("08:00-12:00");
        existingBooking.setApartment(apartment);
        existingBooking.setUser(user);

        //mock that booking exists in database
        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(existingBooking));

        //mock that timeslot is NOT taken by someone else (or that it's the same booking)
        when(bookingRepository.findByBookingDateAndTimeSlot(futureDate, newTimeSlot)).thenReturn(Optional.empty());

        //mock that save returns booking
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

        User user = new User();
        user.setId(1L);
        user.setApartment(apartment);
        user.setUserType(UserType.RESIDENT);

        Booking existingBooking = new Booking();
        existingBooking.setId(bookingId);
        existingBooking.setUser(user);
        existingBooking.setApartment(apartment);

        Booking conflictingBooking = new Booking();
        conflictingBooking.setId(2L); //another ID (someone else has booked that time slot)

        when(bookingRepository.findById(bookingId)).thenReturn(Optional.of(existingBooking));
        when(bookingRepository.findByBookingDateAndTimeSlot(futureDate, takenTimeSlot)).thenReturn(Optional.of(conflictingBooking));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.updateBooking(bookingId, futureDate, takenTimeSlot, user)
        );

        assertEquals("This time slot is already booked on this date.", exception.getMessage());
        verify(bookingRepository, never()).save(any(Booking.class));
    }
}
