package com.example.laundrybackend.repository;

import com.example.laundrybackend.model.Booking;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    boolean existsByBookingDateAndTimeSlot(LocalDate bookingDate, String timeSlot);

    Optional<Booking> findByBookingDateAndTimeSlot(LocalDate bookingDate, String timeSlot);

    List<Booking> findByUser(User user);
    List<Booking> findByUserAndBookingDate(User user, LocalDate bookingDate);
    List<Booking> findByUserAndApartmentId(User user, Long apartmentId);
    List<Booking> findByBookingDate(LocalDate bookingDate);
    List<Booking> findByApartmentId(Long apartmentId);
    List<Booking> findByBookingDateAndApartmentId(LocalDate bookingDate, Long apartmentId);
    List<Booking> findByUserAndBookingDateAndApartmentId(User user, LocalDate bookingDate, Long apartmentId);

    boolean existsByApartmentIdAndBookingDateGreaterThanEqual (Long apartmentId, LocalDate date);
    boolean existsByUserIdAndBookingDateGreaterThanEqual(Long userId, LocalDate date);
    boolean existsByApartmentIdAndUserUserTypeAndBookingDateGreaterThanEqual(Long apartmentId, UserType userType, LocalDate date);

    
}
