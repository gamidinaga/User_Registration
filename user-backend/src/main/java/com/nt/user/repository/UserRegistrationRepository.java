package com.nt.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nt.user.entity.UserRegistration;

@Repository
public interface UserRegistrationRepository extends JpaRepository<UserRegistration, Integer> {
	java.util.Optional<UserRegistration> findByEmailIgnoreCase(String email);
	boolean existsByEmailIgnoreCaseAndIdNot(String email, int id);
}
