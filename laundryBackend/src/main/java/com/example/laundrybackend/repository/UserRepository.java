package com.example.laundrybackend.repository;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.User;
import com.example.laundrybackend.model.UserType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    long countByBoardRole(BoardRole boardRole);

    boolean existsByEmail(String email);

    List<User> findByUserTypeAndParkedFalseAndLeaseEndDateIsNotNullAndLeaseEndDateBefore(
            UserType userType,
            LocalDate cutoffDate
    );
}
