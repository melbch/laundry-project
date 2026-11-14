package com.example.laundrybackend.repository;

import com.example.laundrybackend.model.BoardRole;
import com.example.laundrybackend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    long countByBoardRole(BoardRole boardRole);
}
