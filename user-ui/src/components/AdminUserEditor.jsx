import { useEffect, useState } from 'react';
import { userApi } from '../api/userApi';

const EMPTY_REFERENCES = { countries: [], states: [], languages: [] };

function todayAsDateInput() {
    const today = new Date();
    const month = String(today.getMonth() + 1).padStart(2, '0');
    const day = String(today.getDate()).padStart(2, '0');
    return `${today.getFullYear()}-${month}-${day}`;
}

export default function AdminUserEditor({ user, onSaved, onCancel }) {
    const [formData, setFormData] = useState({
        firstName: user.firstName || '',
        lastName: user.lastName || '',
        dob: user.dob || '',
        email: user.email || '',
        phone: user.phone || '',
        address: user.address || '',
        stateCode: user.stateCode || '',
        countryCode: user.countryCode || '',
        gender: user.gender || '',
        langId: user.langId || [],
    });
    const [references, setReferences] = useState(EMPTY_REFERENCES);
    const [loadingReferences, setLoadingReferences] = useState(true);
    const [referenceError, setReferenceError] = useState('');
    const [referenceAttempt, setReferenceAttempt] = useState(0);
    const [saving, setSaving] = useState(false);
    const [formError, setFormError] = useState('');
    const [fieldErrors, setFieldErrors] = useState({});

    useEffect(() => {
        let current = true;
        Promise.all([userApi.getCountries(), userApi.getStates(), userApi.getLanguages()])
            .then(([countries, states, languages]) => {
                if (current) {
                    setReferences({
                        countries: countries.data || [],
                        states: states.data || [],
                        languages: languages.data || [],
                    });
                }
            })
            .catch((error) => {
                if (current) setReferenceError(error.message || 'Could not load profile options.');
            })
            .finally(() => {
                if (current) setLoadingReferences(false);
            });

        return () => {
            current = false;
        };
    }, [referenceAttempt]);

    const handleChange = (event) => {
        const { name, value } = event.target;
        const nextValue = name === 'langId'
            ? Array.from(event.target.selectedOptions, (option) => option.value)
            : value;
        setFormData((current) => ({ ...current, [name]: nextValue }));
        if (fieldErrors[name]) {
            setFieldErrors((current) => {
                const nextErrors = { ...current };
                delete nextErrors[name];
                return nextErrors;
            });
        }
    };

    const fieldProps = (name) => ({
        'aria-invalid': Boolean(fieldErrors[name]),
        'aria-describedby': fieldErrors[name] ? `${name}-error` : undefined,
        className: fieldErrors[name] ? 'input-error' : '',
    });

    const handleSubmit = async (event) => {
        event.preventDefault();
        setSaving(true);
        setFormError('');
        setFieldErrors({});
        const payload = { ...formData, username: user.username };
        try {
            const response = await userApi.updateUser(user.userid, payload);
            onSaved({ ...user, ...formData }, response.data);
        } catch (error) {
            setFormError(error.message || 'Could not update this account.');
            setFieldErrors(error.fieldErrors || {});
        } finally {
            setSaving(false);
        }
    };

    return (
        <section className="admin-user-editor" aria-labelledby="admin-user-editor-title">
            <div className="admin-user-editor-heading">
                <div>
                    <p className="landing-eyebrow">Admin service</p>
                    <h2 id="admin-user-editor-title">Edit user profile</h2>
                    <p>Update account details for <strong>{user.username}</strong>.</p>
                </div>
                <button className="btn btn-outline-crimson" type="button" onClick={onCancel} disabled={saving}>
                    Cancel
                </button>
            </div>

            {formError && <p className="banner banner-error" role="alert">{formError}</p>}
            {referenceError && (
                <div className="banner banner-error" role="alert">
                    <p>{referenceError}</p>
                    <button
                        className="btn btn-outline-crimson"
                        type="button"
                        onClick={() => {
                            setLoadingReferences(true);
                            setReferenceError('');
                            setReferenceAttempt((attempt) => attempt + 1);
                        }}
                    >
                        Retry loading options
                    </button>
                </div>
            )}

            <form className="form-body admin-user-editor-form" onSubmit={handleSubmit}>
                <div className="form-grid">
                    <div className="form-group">
                        <label htmlFor="admin-firstName">First name *</label>
                        <input id="admin-firstName" name="firstName" value={formData.firstName} onChange={handleChange} maxLength={50} required {...fieldProps('firstName')} />
                        {fieldErrors.firstName && <span id="firstName-error" className="error-text">{fieldErrors.firstName}</span>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="admin-lastName">Last name *</label>
                        <input id="admin-lastName" name="lastName" value={formData.lastName} onChange={handleChange} maxLength={50} required {...fieldProps('lastName')} />
                        {fieldErrors.lastName && <span id="lastName-error" className="error-text">{fieldErrors.lastName}</span>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="admin-email">Email *</label>
                        <input id="admin-email" name="email" type="email" value={formData.email} onChange={handleChange} required {...fieldProps('email')} />
                        {fieldErrors.email && <span id="email-error" className="error-text">{fieldErrors.email}</span>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="admin-dob">Date of birth *</label>
                        <input id="admin-dob" name="dob" type="date" value={formData.dob} onChange={handleChange} max={todayAsDateInput()} required {...fieldProps('dob')} />
                        {fieldErrors.dob && <span id="dob-error" className="error-text">{fieldErrors.dob}</span>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="admin-phone">Phone *</label>
                        <input id="admin-phone" name="phone" type="tel" value={formData.phone} onChange={handleChange} required {...fieldProps('phone')} />
                        {fieldErrors.phone && <span id="phone-error" className="error-text">{fieldErrors.phone}</span>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="admin-gender">Gender *</label>
                        <select id="admin-gender" name="gender" value={formData.gender} onChange={handleChange} required {...fieldProps('gender')}>
                            <option value="">Select gender</option>
                            <option value="F">Female</option>
                            <option value="M">Male</option>
                        </select>
                        {fieldErrors.gender && <span id="gender-error" className="error-text">{fieldErrors.gender}</span>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="admin-countryCode">Country *</label>
                        <select id="admin-countryCode" name="countryCode" value={formData.countryCode} onChange={handleChange} required disabled={loadingReferences} {...fieldProps('countryCode')}>
                            <option value="">Select country</option>
                            {references.countries.map((country) => (
                                <option key={country.countryCode} value={country.countryCode}>{country.countryDesc}</option>
                            ))}
                        </select>
                        {fieldErrors.countryCode && <span id="countryCode-error" className="error-text">{fieldErrors.countryCode}</span>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="admin-stateCode">State *</label>
                        <select id="admin-stateCode" name="stateCode" value={formData.stateCode} onChange={handleChange} required disabled={loadingReferences} {...fieldProps('stateCode')}>
                            <option value="">Select state</option>
                            {references.states.map((state) => (
                                <option key={state.stateCode} value={state.stateCode}>{state.stateDesc}</option>
                            ))}
                        </select>
                        {fieldErrors.stateCode && <span id="stateCode-error" className="error-text">{fieldErrors.stateCode}</span>}
                    </div>
                    <div className="form-group full-width">
                        <label htmlFor="admin-address">Address</label>
                        <input id="admin-address" name="address" value={formData.address} onChange={handleChange} />
                    </div>
                    <div className="form-group full-width">
                        <label htmlFor="admin-langId">Preferred languages *</label>
                        <select id="admin-langId" name="langId" value={formData.langId} onChange={handleChange} multiple required disabled={loadingReferences} {...fieldProps('langId')}>
                            {references.languages.map((language) => (
                                <option key={language.id} value={language.id}>{language.name}</option>
                            ))}
                        </select>
                        <span className="form-hint">Use Ctrl (Windows) or Command (Mac) to choose more than one.</span>
                        {fieldErrors.langId && <span id="langId-error" className="error-text">{fieldErrors.langId}</span>}
                    </div>
                </div>
                <p className="form-hint">Username and role are managed separately. Passwords are never displayed or changed here.</p>
                <div className="admin-user-editor-actions">
                    <button className="btn btn-amber" type="submit" disabled={saving || loadingReferences || Boolean(referenceError)}>
                        {saving ? 'Saving…' : 'Save changes'}
                    </button>
                    <button className="btn btn-outline-crimson" type="button" onClick={onCancel} disabled={saving}>Cancel</button>
                </div>
            </form>
        </section>
    );
}