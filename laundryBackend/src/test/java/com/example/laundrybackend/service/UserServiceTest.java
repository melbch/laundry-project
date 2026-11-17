package com.example.laundrybackend.service;

import com.example.laundrybackend.dto.CreateUserRequest;
import com.example.laundrybackend.dto.UserProfileResponse;
import com.example.laundrybackend.exception.ResourceNotFoundException;
import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApartmentRepository apartmentRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private User superAdmin;
    private User regularUser;
    private Apartment apartment;


    @BeforeEach
    void setUp() {
        apartment = new Apartment("101");
        apartment.setId(1L);

        superAdmin = new User();
        superAdmin.setId(1L);
        superAdmin.setEmail("superadmin@example.com");
        superAdmin.setPassword("encodedPassword");
        superAdmin.setUserType(UserType.RESIDENT);
        superAdmin.setBoardRole(BoardRole.SUPER_ADMIN);
        superAdmin.setApartment(apartment);

        regularUser = new User();
        regularUser.setId(2L);
        regularUser.setEmail("user@example.com");
        regularUser.setPassword("encodedPassword");
        regularUser.setUserType(UserType.RESIDENT);
        regularUser.setBoardRole(BoardRole.NONE);
        regularUser.setApartment(apartment);
    }

    @Test
    void shouldGetProfileSuccessfully() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(regularUser));
        when(bookingRepository.findByUser(regularUser)).thenReturn(List.of());

        UserProfileResponse response = userService.getProfile("user@example.com");

        assertNotNull(response);
        assertEquals("user@example.com", response.email());
    }

    @Test
    void shouldThrowExceptionWhenProfileNotFound() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                userService.getProfile("unknown@example.com")
        );
    }

    @Test
    void shouldCreateUserSuccessfullyWhenResident() {
        CreateUserRequest request = new CreateUserRequest(
                "New User",
                "new@example.com",
                "password123",
                UserType.RESIDENT,
                1L,
                BoardRole.NONE,
                null,
                null
        );

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));
        when(passwordEncoder.encode("password123")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserProfileResponse response = userService.createUser(request, superAdmin);

        assertNotNull(response);
        assertEquals("New User", response.name());
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    void shouldDenyBoardRoleCreationWhenNotSuperAdmin() {
        CreateUserRequest request = new CreateUserRequest(
                "Board Member",
                "board@example.com",
                "password123",
                UserType.RESIDENT,
                1L,
                BoardRole.ADMIN,
                null,
                null
        );

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));

        assertThrows(AccessDeniedException.class, () ->
                userService.createUser(request, regularUser)
        );
        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionWhenResidentHasLeaseEndDate() {
        CreateUserRequest request = new CreateUserRequest(
                "Bad Resident",
                "bad@example.com",
                "password123",
                UserType.RESIDENT,
                1L,
                BoardRole.NONE,
                LocalDate.now(),
                LocalDate.now().plusMonths(6)
        );

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));

        assertThrows(IllegalArgumentException.class, () ->
                userService.createUser(request, superAdmin)
        );
    }

    @Test
    void shouldThrowExceptionWhenSubtenantHasMissingLeaseEndDate() {
        CreateUserRequest request = new CreateUserRequest(
                "Bad Subtenant",
                "subtenant@example.com",
                "password123",
                UserType.SUBTENANT,
                1L,
                BoardRole.NONE,
                LocalDate.now(),
                null
        );

        when(apartmentRepository.findById(1L)).thenReturn(Optional.of(apartment));

        assertThrows(IllegalArgumentException.class, () ->
                userService.createUser(request, superAdmin)
        );
    }

    @Test
    void shouldThrowExceptionWhenDeletingLastSuperAdmin() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(superAdmin));
        when(userRepository.countByBoardRole(BoardRole.SUPER_ADMIN)).thenReturn(1L);

        IllegalStateException exception = assertThrows(IllegalStateException.class, () ->
                userService.deleteUser(1L, superAdmin)
        );

        assertEquals("Cannot delete/anonymize the last SUPER_ADMIN from the system.", exception.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldDeleteAndAnonymizeUserSuccessfully() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(regularUser));
        when(bookingRepository.findByUser(regularUser)).thenReturn(List.of());

        assertDoesNotThrow(() -> userService.deleteUser(2L, superAdmin));

        assertEquals("Previous resident", regularUser.getName());
        assertTrue(regularUser.isParked());
        verify(userRepository, times(1)).save(regularUser);
    }
}
