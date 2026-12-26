package com.nt.user.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nt.user.entity.UserCredentials;

@Repository
public interface UserCredentialsRepository extends JpaRepository<UserCredentials, Integer> {

	Optional<UserCredentials> findByUsernameIgnoreCase(String username);

	Optional<UserCredentials> findByUserRegistration_EmailIgnoreCase(String email);

	boolean existsByUsernameIgnoreCase(String username);

	boolean existsByUsernameIgnoreCaseAndIdNot(String username, int id);
}