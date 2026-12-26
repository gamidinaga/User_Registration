package com.nt.user.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.nt.common.utils.State;

@Repository
public interface StateRepository extends JpaRepository<State, Integer> {

    Optional<State> findByStateCode(String stateCode);
}
