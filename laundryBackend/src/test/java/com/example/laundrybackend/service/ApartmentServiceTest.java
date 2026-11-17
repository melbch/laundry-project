package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.ApartmentDetailResponse;
import com.example.laundrybackend.dto.ApartmentRequest;
import com.example.laundrybackend.dto.ApartmentResponse;
import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.BookingRepository;
import com.example.laundrybackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApartmentServiceTest {

    @Mock
    private ApartmentRepository apartmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BookingRepository bookingRepository;

    @InjectMocks
    private BookingService bookingService;

    @InjectMocks
    private ApartmentService apartmentService;

    private User adminUser;
    private User superAdminUser;
    private User regularUser;

    @BeforeEach
    void setUp() {
        adminUser = new User();
        adminUser.setEmail("admin@example.com");
    }

    @Test
    void shouldGetAllApartmentsWhenUserIsAdmin() {
        User admin = mock(User.class);
        when(admin.isAdmin()).thenReturn(true);
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));

        Apartment apartment = new Apartment("101");
        when(apartmentRepository.findAll()).thenReturn(List.of(apartment));

        List<ApartmentResponse> result = apartmentService.getAllApartments("admin@example.com");

        assertThat(result).hasSize(1);
        verify(apartmentRepository, times(1)).findAll();
    }

    @Test
    void shouldDenyGetAllApartmentsWhenNotAdmin() {
        User regular = mock(User.class);
        when(regular.isAdmin()).thenReturn(false);
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(regular));

        assertThrows(AccessDeniedException.class, () ->
                apartmentService.getAllApartments("user@example.com")
        );
        verifyNoInteractions(apartmentRepository);
    }

    @Test
    void shouldGetApartmentByIdWhenAdmin() {
        User admin = mock(User.class);
        when(admin.isAdmin()).thenReturn(true);
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));

        Apartment apartment = new Apartment("101");
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));

        ApartmentDetailResponse response = apartmentService.getApartmentById(1L, "admin@example.com");

        assertNotNull(response);
    }

    @Test
    void shouldThrowExceptionWhenCreatingExistingApartmentNumber() {
        User superAdmin = mock(User.class);
        when(superAdmin.isSuperAdmin()).thenReturn(true);
        when(userRepository.findByEmail("super@example.com")).thenReturn(Optional.of(superAdmin));

        ApartmentRequest request = new ApartmentRequest("101");
        when(apartmentRepository.existsByApartmentNumber("101")).thenReturn(true);

        IllegalStateException exception = assertThrows(IllegalStateException.class, () ->
                apartmentService.createApartment("super@example.com", request)
        );

        assertEquals("An apartment with number 101 already exists.", exception.getMessage());
        verify(apartmentRepository, never()).save(any(Apartment.class));
    }

    @Test
    void shouldCreateApartmentWhenSuperAdmin() {
        User superAdmin = mock(User.class);
        when(superAdmin.isSuperAdmin()).thenReturn(true);
        when(userRepository.findByEmail("super@example.com")).thenReturn(Optional.of(superAdmin));

        ApartmentRequest request = new ApartmentRequest("202");
        when(apartmentRepository.existsByApartmentNumber("202")).thenReturn(false);
        when(apartmentRepository.save(any(Apartment.class))).thenAnswer(inv -> inv.getArgument(0));

        ApartmentResponse response = apartmentService.createApartment("super@example.com", request);

        assertNotNull(response);
        verify(apartmentRepository, times(1)).save(any(Apartment.class));
    }

    @Test
    void shouldDenyApartmentCreationWhenNotSuperAdmin() {
        User regular = mock(User.class);
        when(regular.isSuperAdmin()).thenReturn(false);
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(regular));

        ApartmentRequest request = new ApartmentRequest("101");

        assertThrows(AccessDeniedException.class, () ->
                apartmentService.createApartment("user@example.com", request)
        );
    }

    @Test
    void shouldUpdateApartmentSuccessfully() {
        User superAdmin = mock(User.class);
        when(superAdmin.isSuperAdmin()).thenReturn(true);
        when(userRepository.findByEmail("super@example.com")).thenReturn(Optional.of(superAdmin));

        Apartment existingApartment = new Apartment("101");
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(existingApartment));
        when(apartmentRepository.existsByApartmentNumber("102")).thenReturn(false);
        when(apartmentRepository.save(any(Apartment.class))).thenAnswer(inv -> inv.getArgument(0));

        ApartmentRequest request = new ApartmentRequest("102");
        ApartmentResponse response = apartmentService.updateApartment(1L, "super@example.com", request);

        assertNotNull(response);
        assertEquals("102", existingApartment.getApartmentNumber());
    }

    @Test
    void shouldDeleteApartmentSuccessfully() {
        User superAdmin = mock(User.class);
        when(superAdmin.isSuperAdmin()).thenReturn(true);
        when(userRepository.findByEmail("super@example.com")).thenReturn(Optional.of(superAdmin));

        Apartment apartment = new Apartment("101");
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(bookingRepository.existsByApartmentIdAndBookingDateGreaterThanEqual(eq(1L), any(LocalDate.class))).
                thenReturn(false);

        assertDoesNotThrow(() -> apartmentService.deleteApartment(1L, "super@example.com"));
        verify(apartmentRepository, times(1)).delete(apartment);
    }

    @Test
    void shouldThrowExceptionWhenDeletingApartmentWithActiveResidents() {
        User superAdmin = mock(User.class);
        when(superAdmin.isSuperAdmin()).thenReturn(true);
        when(userRepository.findByEmail("super@example.com")).thenReturn(Optional.of(superAdmin));

        Apartment apartment = mock(Apartment.class);
        User resident = new User();
        when(apartment.getUsers()).thenReturn(List.of(resident));

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));

        IllegalStateException exception = assertThrows(IllegalStateException.class, () ->
                apartmentService.deleteApartment(1L, "super@example.com")
        );

        assertEquals("Cannot delete apartment because it still has active residents.", exception.getMessage());
        verify(apartmentRepository, never()).delete(any());
    }

    @Test
    void shouldThrowExceptionWhenDeletingApartmentWithFutureBookings() {
        User superAdmin = mock(User.class);
        when(superAdmin.isSuperAdmin()).thenReturn(true);
        when(userRepository.findByEmail("super@example.com")).thenReturn(Optional.of(superAdmin));

        Apartment apartment = new Apartment("101");
        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(bookingRepository.existsByApartmentIdAndBookingDateGreaterThanEqual(eq(1L), any(LocalDate.class))).
                thenReturn(true);

        IllegalStateException exception = assertThrows(IllegalStateException.class, () ->
                apartmentService.deleteApartment(1L, "super@example.com")
        );

        assertEquals("Cannot delete apartment because it has active future bookings.", exception.getMessage());
        verify(apartmentRepository, never()).delete(any());
    }
}
