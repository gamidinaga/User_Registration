package com.nt.user.entity;

import java.io.Serializable;
import java.util.Date;

import jakarta.persistence.*;

@Entity
@Table(name = "user_credentials", uniqueConstraints = @UniqueConstraint(name = "uk_user_credentials_username", columnNames = "user_name"))
public class UserCredentials implements Serializable {

	/**
	* 
	*/
	private static final long serialVersionUID = 1L;
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID", length = 19)
	private int id;

	@Column(name = "user_name", length = 100, nullable = false)
	private String username;
	@Column(name = "user_password", length = 255, nullable = false)
	private String password;

	@Enumerated(EnumType.STRING)
	@Column(name = "user_status", length = 10, nullable = false)
	private UserStatus userStatus;

	@Enumerated(EnumType.STRING)
	@Column(name = "user_role", length = 20, nullable = false)
	private UserRole role = UserRole.USER;
	
	@Column(name = "user_auth_value", length = 100, nullable = false)
	private String authValue;
	@Column(name = "VERIFICATION_CODE_EXPIRES_AT")
	private Date verificationCodeExpiresAt;
	@Column(name = "VERIFICATION_ATTEMPTS", nullable = false)
	private int verificationAttempts;
	@Column(name = "PASSWORD_RESET_CODE_HASH", length = 255)
	private String passwordResetCodeHash;
	@Column(name = "PASSWORD_RESET_CODE_EXPIRES_AT")
	private Date passwordResetCodeExpiresAt;
	@Column(name = "PASSWORD_RESET_ATTEMPTS", nullable = false)
	private int passwordResetAttempts;
	
	@Column(name = "CREATED_DATE")
	private Date userCreatedDate;
	@Column(name = "UPDATED_DATE")
	private Date userUpdatedDate;
	@Column(name = "ACTIVATION_DATE")
	private Date userActivationDate;
	
	@OneToOne
	@JoinColumn(name = "user_id")
	private UserRegistration userRegistration;

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public UserStatus getUserStatus() {
		return userStatus;
	}

	public void setUserStatus(UserStatus userStatus) {
		this.userStatus = userStatus;
	}

	public UserRole getRole() {
		return role;
	}

	public void setRole(UserRole role) {
		this.role = role;
	}

	public String getAuthValue() {
		return authValue;
	}

	public void setAuthValue(String authValue) {
		this.authValue = authValue;
	}

	public Date getVerificationCodeExpiresAt() {
		return verificationCodeExpiresAt;
	}

	public void setVerificationCodeExpiresAt(Date verificationCodeExpiresAt) {
		this.verificationCodeExpiresAt = verificationCodeExpiresAt;
	}

	public int getVerificationAttempts() {
		return verificationAttempts;
	}

	public void setVerificationAttempts(int verificationAttempts) {
		this.verificationAttempts = verificationAttempts;
	}

	public String getPasswordResetCodeHash() {
		return passwordResetCodeHash;
	}

	public void setPasswordResetCodeHash(String passwordResetCodeHash) {
		this.passwordResetCodeHash = passwordResetCodeHash;
	}

	public Date getPasswordResetCodeExpiresAt() {
		return passwordResetCodeExpiresAt;
	}

	public void setPasswordResetCodeExpiresAt(Date passwordResetCodeExpiresAt) {
		this.passwordResetCodeExpiresAt = passwordResetCodeExpiresAt;
	}

	public int getPasswordResetAttempts() {
		return passwordResetAttempts;
	}

	public void setPasswordResetAttempts(int passwordResetAttempts) {
		this.passwordResetAttempts = passwordResetAttempts;
	}

	public Date getUserCreatedDate() {
		return userCreatedDate;
	}

	public void setUserCreatedDate(Date userCreatedDate) {
		this.userCreatedDate = userCreatedDate;
	}

	public Date getUserUpdatedDate() {
		return userUpdatedDate;
	}

	public void setUserUpdatedDate(Date userUpdatedDate) {
		this.userUpdatedDate = userUpdatedDate;
	}

	public Date getUserActivationDate() {
		return userActivationDate;
	}

	public void setUserActivationDate(Date userActivationDate) {
		this.userActivationDate = userActivationDate;
	}

	public UserRegistration getUserRegistration() {
		return userRegistration;
	}

	public void setUserRegistration(UserRegistration userRegistration) {
		this.userRegistration = userRegistration;
	}

	@Override
	public String toString() {
		return "UserCredentials [id=" + id + ", username=" + username + ", userStatus=" + userStatus + "]";
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + id;
		return result;
	}

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		UserCredentials other = (UserCredentials) obj;
		if (id != other.id)
			return false;
		return true;
	}

}
