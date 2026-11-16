package com.example.laundrybackend.config;

import com.example.laundrybackend.model.*;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.LaundryRoomRepository;
import com.example.laundrybackend.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.List;

@Configuration
@Profile("!test")
public class DataInitializer {

    @Bean
    public CommandLineRunner initData(UserRepository userRepository,
                                      ApartmentRepository apartmentRepository,
                                      LaundryRoomRepository laundryRoomRepository,
                                      PasswordEncoder passwordEncoder) {
        return args -> {

            if (laundryRoomRepository.count() == 0) {
                LaundryRoom room1 = new LaundryRoom("Laundry 1", LaundryRoomType.ORDINARY);
                LaundryRoom room2 = new LaundryRoom("Laundry 2", LaundryRoomType.ORDINARY);
                LaundryRoom room3 = new LaundryRoom("Laundry 3", LaundryRoomType.ORDINARY);
                LaundryRoom emergencyRoom = new LaundryRoom("Emergency Laundry", LaundryRoomType.EMERGENCY);

                laundryRoomRepository.saveAll(List.of(room1, room2, room3, emergencyRoom));
                System.out.println("Laundry rooms have been added to the database!");
            }

            //check if users already exists to avoid duplicates at restart
            if (userRepository.count() == 0) {

                // Apartment 101 (Where Anna and Erik live, along with subtenant Johan)
                Apartment apt101 = new Apartment();
                apt101.setApartmentNumber("101");
                apartmentRepository.save(apt101);

                User residentAnna = new User();
                residentAnna.setName("Anna Andersson");
                residentAnna.setEmail("anna@example.com");
                residentAnna.setPassword(passwordEncoder.encode("password123"));
                residentAnna.setUserType(UserType.RESIDENT);
                residentAnna.setBoardRole(BoardRole.NONE);
                residentAnna.setApartment(apt101);
                residentAnna.setLeaseStartDate(LocalDate.of(2023, 5, 1));
                userRepository.save(residentAnna);

                User adminErik = new User();
                adminErik.setName("Erik Eriksson");
                adminErik.setEmail("erik@example.com");
                adminErik.setPassword(passwordEncoder.encode("password123"));
                adminErik.setUserType(UserType.RESIDENT);
                adminErik.setBoardRole(BoardRole.ADMIN);
                adminErik.setApartment(apt101);
                adminErik.setLeaseStartDate(LocalDate.of(2021, 4, 21));
                userRepository.save(adminErik);

                User subtenantJohan = new User();
                subtenantJohan.setName("Johan Subtenanter");
                subtenantJohan.setEmail("johan@example.com");
                subtenantJohan.setPassword(passwordEncoder.encode("password123"));
                subtenantJohan.setUserType(UserType.SUBTENANT);
                subtenantJohan.setBoardRole(BoardRole.NONE);
                subtenantJohan.setApartment(apt101);
                subtenantJohan.setLeaseStartDate(LocalDate.now().minusMonths(1));
                subtenantJohan.setLeaseEndDate(LocalDate.now().plusMonths(6));
                userRepository.save(subtenantJohan);

                // Apartment 102 (Where Lisa lives)
                Apartment apt102 = new Apartment();
                apt102.setApartmentNumber("102");
                apartmentRepository.save(apt102);

                User superAdminLisa = new User();
                superAdminLisa.setName("Lisa Larsson");
                superAdminLisa.setEmail("lisa@example.com");
                superAdminLisa.setPassword(passwordEncoder.encode("password123"));
                superAdminLisa.setUserType(UserType.RESIDENT);
                superAdminLisa.setBoardRole(BoardRole.SUPER_ADMIN);
                superAdminLisa.setApartment(apt102);
                superAdminLisa.setLeaseStartDate(LocalDate.of(2020, 8, 16));
                userRepository.save(superAdminLisa);

                // Apartment 103 where Frida lives
                Apartment apt103 = new Apartment();
                apt103.setApartmentNumber("103");
                apartmentRepository.save(apt103);

                User residentFrida = new User();
                residentFrida.setName("Frida Fredriksson");
                residentFrida.setEmail("frida@example.com");
                residentFrida.setPassword(passwordEncoder.encode("password123"));
                residentFrida.setUserType(UserType.RESIDENT);
                residentFrida.setBoardRole(BoardRole.NONE);
                residentFrida.setApartment(apt103);
                residentFrida.setLeaseStartDate(LocalDate.of(2025, 11, 4));
                userRepository.save(residentFrida);

                // Apartment 104, which Adam sublets
                Apartment apt104 = new Apartment();
                apt104.setApartmentNumber("104");
                apartmentRepository.save(apt104);

                User parkedResident = new User();
                parkedResident.setName("Adam Adamsson");
                parkedResident.setEmail("adam@example.com");
                parkedResident.setPassword(passwordEncoder.encode("password123")); //safely encrypted with BCrypt
                parkedResident.setUserType(UserType.RESIDENT);
                parkedResident.setBoardRole(BoardRole.NONE);
                parkedResident.setApartment(apt104);
                parkedResident.setParked(true);
                parkedResident.setLeaseStartDate(LocalDate.of(2021, 1, 15));
                userRepository.save(parkedResident);

                System.out.println("Testdata har lagts till i databasen!");
            }
        };
    }
}
