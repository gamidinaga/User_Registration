import { useEffect, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import DobPicker from './DobPicker';
import {
    clearFieldError,
    clearFormFeedback,
    fetchReferenceData,
    registerNewUser,
} from '../store/usersSlice';

const PHONE_RULES = {
    IN: {
        dialCode: '+91',
        minDigits: 10,
        maxDigits: 10,
        placeholder: '+91 9876543210 (10 digits)',
    },
    US: {
        dialCode: '+1',
        minDigits: 10,
        maxDigits: 10,
        placeholder: '+1 4155550199 (10 digits)',
    },
    MY: {
        dialCode: '+60',
        minDigits: 9,
        maxDigits: 10,
        placeholder: '+60 123456789 (9-10 digits)',
    },
    DEFAULT: {
        dialCode: '+',
        minDigits: 8,
        maxDigits: 15,
        placeholder: '+00 1234567890',
    },
};


const INITIAL_FORM = {
    firstName: '',
    lastName: '',
    email: '',
    dob: '',
    phone: '',
    address: '',
    countryCode: '',
    stateCode: '',
    langId: [],
    gender: 'M',
    password: '',
    confirmPassword: '',
};

export default function RegisterForm({ onRegistrationSuccess }) {
    const dispatch = useDispatch();
    const {
        countries,
        states,
        languages,
        loadingRefs,
        submitting,
        errorMessage,
        fieldErrors: serverFieldErrors,
    } = useSelector((state) => state.users);

    const [formData, setFormData] = useState(INITIAL_FORM);
    const [clientErrors, setClientErrors] = useState({});
    const [showPassword, setShowPassword] = useState(false);

    // Merge client-side errors and backend @Valid errors cleanly
    const errors = { ...serverFieldErrors, ...clientErrors };
    const selectedCountryCode = formData.countryCode || countries[0]?.countryCode || '';
    const selectedStateCode = formData.stateCode || states[0]?.stateCode || '';
    const activePhoneRule = PHONE_RULES[selectedCountryCode] || PHONE_RULES.DEFAULT;
    const selectedPhone = formData.phone || (selectedCountryCode ? `${activePhoneRule.dialCode} ` : '');
    const errorProps = (field) => ({
        'aria-invalid': Boolean(errors[field]),
        'aria-describedby': errors[field] ? `${field}-error` : undefined,
    });


    // 1. Fetch dropdowns & checkboxes on initial mount
    useEffect(() => {
        dispatch(fetchReferenceData());
    }, [dispatch]);

    const handleChange = (e) => {
        const { name, value } = e.target;

        if (name === 'countryCode') {
            const rule = PHONE_RULES[value] || PHONE_RULES.DEFAULT;
            setFormData((prev) => ({
                ...prev,
                countryCode: value,
                phone: `${rule.dialCode} `,
            }));
        } else if (name === 'phone') {
            const rule = PHONE_RULES[selectedCountryCode] || PHONE_RULES.DEFAULT;
            const prefix = `${rule.dialCode} `;
            // Keep the country dial code locked at the start & restrict digits to maxDigits
            const withoutPrefix = value.startsWith(rule.dialCode)
                ? value.slice(rule.dialCode.length)
                : value;
            const digitsOnly = withoutPrefix.replace(/\D/g, '').slice(0, rule.maxDigits);
            setFormData((prev) => ({
                ...prev,
                phone: `${prefix}${digitsOnly}`,
            }));
        } else {
            setFormData((prev) => ({ ...prev, [name]: value }));
        }

        if (clientErrors[name]) {
            setClientErrors((prev) => ({ ...prev, [name]: '' }));
        }
        if (serverFieldErrors[name]) {
            dispatch(clearFieldError(name));
        }
    };

    const handleLanguageToggle = (id) => {
        setFormData((prev) => {
            const exists = prev.langId.includes(id);
            const updated = exists
                ? prev.langId.filter((item) => item !== id)
                : [...prev.langId, id];
            return { ...prev, langId: updated };
        });

        if (clientErrors.langId) {
            setClientErrors((prev) => ({ ...prev, langId: '' }));
        }
        if (serverFieldErrors.langId) {
            dispatch(clearFieldError('langId'));
        }
    };

    const validateClient = () => {
        const nextErrors = {};
        if (!formData.firstName.trim()) nextErrors.firstName = 'First name is required';
        if (!formData.lastName.trim()) nextErrors.lastName = 'Last name is required';

        if (!formData.email.trim()) {
            nextErrors.email = 'Email is required';
        } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.email)) {
            nextErrors.email = 'Please enter a valid email address';
        }

        const [year, month, day] = formData.dob.split('-').map(Number);
        const birthDate = new Date(year, month - 1, day);
        const isValidDate = /^\d{4}-\d{2}-\d{2}$/.test(formData.dob)
            && birthDate.getFullYear() === year
            && birthDate.getMonth() === month - 1
            && birthDate.getDate() === day;
        if (!isValidDate) {
            nextErrors.dob = 'Please select Year, Month, and Day';
        } else {
            const today = new Date();
            const todayString = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
            if (formData.dob >= todayString) {
                nextErrors.dob = 'Date of birth must be in the past';
            }
        }

        if (!countries.some((country) => country.countryCode === selectedCountryCode)) {
            nextErrors.countryCode = 'Please select a valid country';
        }
        if (!states.some((state) => state.stateCode === selectedStateCode)) {
            nextErrors.stateCode = 'Please select a valid state';
        }
        if (!['M', 'F'].includes(formData.gender)) {
            nextErrors.gender = 'Please select a valid gender';
        }

        const rule = PHONE_RULES[selectedCountryCode] || PHONE_RULES.DEFAULT;
        const localDigits = selectedPhone.startsWith(rule.dialCode)
            ? selectedPhone.slice(rule.dialCode.length).replace(/\D/g, '')
            : selectedPhone.replace(/\D/g, '');

        if (!localDigits) {
            nextErrors.phone = `Phone number is required (${rule.dialCode} + ${rule.minDigits === rule.maxDigits ? rule.maxDigits : `${rule.minDigits}-${rule.maxDigits}`} digits)`;
        } else if (localDigits.length < rule.minDigits || localDigits.length > rule.maxDigits) {
            nextErrors.phone = `${selectedCountryCode} phone requires ${
                rule.minDigits === rule.maxDigits ? rule.maxDigits : `${rule.minDigits}-${rule.maxDigits}`
            } digits after ${rule.dialCode}`;
        }


        const hasInvalidLanguage = formData.langId.some((id) => !languages.some((language) => language.id === id));
        if (formData.langId.length === 0 || hasInvalidLanguage) {
            nextErrors.langId = 'Select at least one valid language';
        }

        if (!formData.password.trim()) {
            nextErrors.password = 'Password cannot be blank';
        } else if (formData.password.length < 4 || formData.password.length > 50) {
            nextErrors.password = 'Password must be between 4 and 50 characters';
        }

        if (formData.password !== formData.confirmPassword) {
            nextErrors.confirmPassword = 'Passwords do not match';
        }

        return nextErrors;
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        const validation = validateClient();
        if (Object.keys(validation).length > 0) {
            setClientErrors(validation);
            return;
        }

        const payload = {
            firstName: formData.firstName.trim(),
            lastName: formData.lastName.trim(),
            email: formData.email.trim(),
            dob: formData.dob,
            phone: selectedPhone.trim(),
            address: formData.address.trim(),
            countryCode: selectedCountryCode,
            stateCode: selectedStateCode,
            langId: formData.langId,
            gender: formData.gender,
            password: formData.password,
        };

        const result = await dispatch(registerNewUser(payload));
        if (registerNewUser.fulfilled.match(result)) {
            onRegistrationSuccess?.();
        }
    };

    const handleReset = () => {
        setClientErrors({});
        dispatch(clearFormFeedback());
        setFormData({
            ...INITIAL_FORM,
            countryCode: countries[0]?.countryCode || '',
            stateCode: states[0]?.stateCode || '',
        });
    };

    if (loadingRefs) {
        return <div className="card loading-box">Loading registration form options...</div>;
    }

    return (
        <div className="card">
            <div className="card-header-crimson">
                <div>
                    <h2>New User Registration</h2>
                    <p className="header-sub">Create your account to receive an email verification link</p>
                </div>
                <span className="badge-amber">* Mandatory Fields</span>
            </div>

            {errorMessage && <div className="banner banner-error" role="alert" aria-live="assertive">{errorMessage}</div>}

            <form onSubmit={handleSubmit} className="form-body" noValidate>
                <div className="form-grid">
                    <div className="form-group">
                        <label htmlFor="firstName">First Name *</label>
                        <input
                            id="firstName"
                            name="firstName"
                            type="text"
                            maxLength={50}
                            placeholder="Enter first name"
                            value={formData.firstName}
                            onChange={handleChange}
                            className={errors.firstName ? 'input-error' : ''}
                            required
                            {...errorProps('firstName')}
                        />
                        {errors.firstName && <span id="firstName-error" className="error-text">{errors.firstName}</span>}
                    </div>

                    <div className="form-group">
                        <label htmlFor="lastName">Last Name *</label>
                        <input
                            id="lastName"
                            name="lastName"
                            type="text"
                            maxLength={50}
                            placeholder="Enter last name"
                            value={formData.lastName}
                            onChange={handleChange}
                            className={errors.lastName ? 'input-error' : ''}
                            required
                            {...errorProps('lastName')}
                        />
                        {errors.lastName && <span id="lastName-error" className="error-text">{errors.lastName}</span>}
                    </div>

                    <div className="form-group">
                        <label htmlFor="email">Email Address *</label>
                        <input
                            id="email"
                            name="email"
                            type="email"
                            placeholder="ex: nagaraju@example.com"
                            value={formData.email}
                            onChange={handleChange}
                            className={errors.email ? 'input-error' : ''}
                            required
                            {...errorProps('email')}
                        />
                        {errors.email && <span id="email-error" className="error-text">{errors.email}</span>}
                    </div>

                    <div className="form-group">
                        <label id="dob-label">Date of Birth *</label>
                        <DobPicker
                            value={formData.dob}
                            hasError={Boolean(errors.dob)}
                            errorId="dob-error"
                            labelledBy="dob-label"
                            onChange={(nextDob) => {
                                setFormData((prev) => ({ ...prev, dob: nextDob }));
                                if (clientErrors.dob) {
                                    setClientErrors((prev) => ({ ...prev, dob: '' }));
                                }
                                if (serverFieldErrors.dob) {
                                    dispatch(clearFieldError('dob'));
                                }
                            }}
                        />
                        {errors.dob && <span id="dob-error" className="error-text">{errors.dob}</span>}
                    </div>

                    <div className="form-group">
                        <label htmlFor="countryCode">Country *</label>
                        <select
                            id="countryCode"
                            name="countryCode"
                            value={selectedCountryCode}
                            onChange={handleChange}
                            required
                            {...errorProps('countryCode')}
                        >
                            {countries.map((c) => (
                                <option key={c.countryCode} value={c.countryCode}>
                                    {c.countryDesc}
                                </option>
                            ))}
                        </select>
                        {errors.countryCode && <span id="countryCode-error" className="error-text">{errors.countryCode}</span>}
                    </div>

                    <div className="form-group">
                        <label htmlFor="stateCode">State *</label>
                        <select
                            id="stateCode"
                            name="stateCode"
                            value={selectedStateCode}
                            onChange={handleChange}
                            required
                            {...errorProps('stateCode')}
                        >
                            {states.map((s) => (
                                <option key={s.stateCode} value={s.stateCode}>
                                    {s.stateDesc}
                                </option>
                            ))}
                        </select>
                        {errors.stateCode && <span id="stateCode-error" className="error-text">{errors.stateCode}</span>}
                    </div>

                    <div className="form-group">
                        <label htmlFor="phone">Phone Number *</label>
                        <input
                            id="phone"
                            name="phone"
                            type="tel"
                            placeholder={activePhoneRule.placeholder}
                            value={selectedPhone}
                            onChange={handleChange}
                            className={errors.phone ? 'input-error' : ''}
                            required
                            {...errorProps('phone')}
                        />
                        {errors.phone && <span id="phone-error" className="error-text">{errors.phone}</span>}
                    </div>

                    <div className="form-group">
                        <span id="gender-label">Gender *</span>
                        <div className="choice-row" role="radiogroup" aria-labelledby="gender-label" {...errorProps('gender')}>
                            <label className="choice-label">
                                <input
                                    type="radio"
                                    name="gender"
                                    value="M"
                                    checked={formData.gender === 'M'}
                                    onChange={handleChange}
                                    required
                                    {...errorProps('gender')}
                                />
                                Male (M)
                            </label>
                            <label className="choice-label">
                                <input
                                    type="radio"
                                    name="gender"
                                    value="F"
                                    checked={formData.gender === 'F'}
                                    onChange={handleChange}
                                    required
                                    {...errorProps('gender')}
                                />
                                Female (F)
                            </label>
                        </div>
                        {errors.gender && <span id="gender-error" className="error-text">{errors.gender}</span>}
                    </div>

                    <div className="form-group full-width">
                        <label htmlFor="address">Address</label>
                        <textarea
                            id="address"
                            name="address"
                            rows={2}
                            maxLength={200}
                            placeholder="Enter street address, city..."
                            value={formData.address}
                            onChange={handleChange}
                        />
                    </div>

                    <div className="form-group full-width">
                        <span id="langId-label">Languages Known *</span>
                        <div className="choice-row" role="group" aria-labelledby="langId-label" aria-required="true" {...errorProps('langId')}>
                            {languages.map((lang) => (
                                <label key={lang.id} className="choice-label">
                                    <input
                                        type="checkbox"
                                        checked={formData.langId.includes(lang.id)}
                                        onChange={() => handleLanguageToggle(lang.id)}
                                        {...errorProps('langId')}
                                    />
                                    {lang.name}
                                </label>
                            ))}
                        </div>
                        {errors.langId && <span id="langId-error" className="error-text">{errors.langId}</span>}
                    </div>

                    <div className="form-group">
                        <label htmlFor="password">Password *</label>
                        <div className="password-row">
                            <input
                                id="password"
                                name="password"
                                type={showPassword ? 'text' : 'password'}
                                placeholder="4-50 characters"
                                value={formData.password}
                                onChange={handleChange}
                                className={errors.password ? 'input-error' : ''}
                                maxLength={50}
                                required
                                {...errorProps('password')}
                            />
                            <button
                                type="button"
                                className="btn-eye"
                                onClick={() => setShowPassword((prev) => !prev)}
                            >
                                {showPassword ? 'Hide' : 'Show'}
                            </button>
                        </div>
                        {errors.password && <span id="password-error" className="error-text">{errors.password}</span>}
                    </div>

                    <div className="form-group">
                        <label htmlFor="confirmPassword">Confirm Password *</label>
                        <input
                            id="confirmPassword"
                            name="confirmPassword"
                            type={showPassword ? 'text' : 'password'}
                            placeholder="Re-enter password"
                            value={formData.confirmPassword}
                            onChange={handleChange}
                            className={errors.confirmPassword ? 'input-error' : ''}
                            required
                            {...errorProps('confirmPassword')}
                        />
                        {errors.confirmPassword && (
                            <span id="confirmPassword-error" className="error-text">{errors.confirmPassword}</span>
                        )}
                    </div>
                </div>

                <div className="form-actions">
                    <button type="submit" className="btn btn-amber" disabled={submitting}>
                        {submitting ? 'Registering...' : 'Register User'}
                    </button>
                    <button type="button" className="btn btn-outline-crimson" onClick={handleReset}>
                        Reset
                    </button>
                </div>
            </form>
        </div>
    );
}
