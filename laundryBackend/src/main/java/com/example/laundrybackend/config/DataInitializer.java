package com.example.laundrybackend.config;

import com.example.laundrybackend.model.Apartment;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
import com.example.laundrybackend.repository.ApartmentRepository;
import com.example.laundrybackend.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Profile("!test")
public class DataInitializer {

    @Bean
    public CommandLineRunner initData(UserRepository userRepository,
                                      ApartmentRepository apartmentRepository,
                                      PasswordEncoder passwordEncoder) {
        return args -> {
            //check if users already exists to avoid duplicates at restart
            if (userRepository.count() == 0) {

                //create a test apartment if needed
                Apartment apartment = new Apartment();
                apartment.setApartmentNumber("101");
                apartmentRepository.save(apartment);

                //create a test user (Resident) with encrypted password
                User resident = new User();
                resident.setName("Anna Andersson");
                resident.setEmail("anna@example.com");
                resident.setPassword(passwordEncoder.encode("password123")); //safely encrypted with BCrypt
                resident.setUserType(UserType.RESIDENT);
                resident.setApartment(apartment);
                userRepository.save(resident);

                //create a test user (Subtenant)
                User subtenant = new User();
                subtenant.setName("Johan Subtenanter");
                subtenant.setEmail("johan@example.com");
                subtenant.setPassword(passwordEncoder.encode("password123"));
                subtenant.setUserType(UserType.SUBTENANT);
                subtenant.setApartment(apartment);
                userRepository.save(subtenant);

                System.out.println("Testdata har lagts till i databasen!");
            }
        };
    }
}
