package com.nt.user.service;

import java.util.List;

import com.nt.common.utils.Country;
import com.nt.common.utils.State;
import com.nt.user.entity.UserRegistration;
import com.nt.user.dto.UserRegistrationDto;
import com.nt.user.dto.UserProfileUpdateRequest;
import com.nt.user.dto.UserRoleAssignmentResponse;
import com.nt.user.entity.UserRole;

public interface UserRegistrationService {
	
	  List<Country> findAllCountryList();
	   List<State> findAllStateList();
	  UserRegistration createUser(UserRegistrationDto regDto);
	  UserRegistration updateUser(UserRegistrationDto regDto);
	  UserRegistration updateUser(UserRegistrationDto regDto, String actorUsername);
	UserRegistrationDto getCurrentUserProfile(String username);
	UserRegistrationDto updateCurrentUserProfile(String username, UserProfileUpdateRequest request);
	String adminActivateUser(int userId);
	String adminActivateUser(int userId, String actorUsername);
       List<UserRegistrationDto> getAllUsers();
       UserRoleAssignmentResponse assignUserRole(int userId, UserRole role);
	UserRoleAssignmentResponse assignUserRole(int userId, UserRole role, String actorUsername);
  	  String deleteUserById(int userId); 
	  String deleteUserById(int userId, String actorUsername);
  	   UserRegistrationDto loadUserById(int userid);
  	   String updateUserStatus(int userId,String token);
  	   String verifyEmail(String email, String code);
  }
