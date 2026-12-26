import { useState } from 'react';
import { userApi } from '../api/userApi';

export default function PasswordResetForm({ onBack }) {
    const [email, setEmail] = useState('');
    const [code, setCode] = useState('');
    const [newPassword, setNewPassword] = useState('');
    const [requestSent, setRequestSent] = useState(false);
    const [resetComplete, setResetComplete] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [errorMessage, setErrorMessage] = useState('');
    const [successMessage, setSuccessMessage] = useState('');
    const [fieldErrors, setFieldErrors] = useState({});

    const handleRequestSubmit = async (event) => {
        event.preventDefault();
        setErrorMessage('');
        setSuccessMessage('');
        setFieldErrors({});
        if (!email.trim()) {
            setFieldErrors({ email: 'Enter your email address.' });
            return;
        }
        if (!event.currentTarget.elements.email.validity.valid) {
            setFieldErrors({ email: 'Enter a valid email address.' });
            return;
        }

        setSubmitting(true);
        try {
            await userApi.requestPasswordReset({ email: email.trim() });
            setRequestSent(true);
            setSuccessMessage('If an account exists for this email, a password reset code has been sent.');
        } catch (error) {
            setErrorMessage(error.message || 'Unable to request a password reset. Please try again.');
            setFieldErrors(error.fieldErrors || {});
        } finally {
            setSubmitting(false);
        }
    };

    const handleConfirmSubmit = async (event) => {
        event.preventDefault();
        const nextErrors = {};
        if (!email.trim()) nextErrors.email = 'Enter your email address.';
        else if (!event.currentTarget.elements.email.validity.valid) nextErrors.email = 'Enter a valid email address.';
        if (!code.trim()) nextErrors.code = 'Enter the reset code.';
        if (!newPassword) nextErrors.newPassword = 'Enter a new password.';
        setFieldErrors(nextErrors);
        setErrorMessage('');
        setSuccessMessage('');
        if (Object.keys(nextErrors).length > 0) return;

        setSubmitting(true);
        try {
            const response = await userApi.confirmPasswordReset({
                email: email.trim(),
                code: code.trim(),
                newPassword,
            });
            setCode('');
            setNewPassword('');
            setResetComplete(true);
            setSuccessMessage(response.message || 'Your password has been reset. You can now sign in.');
        } catch (error) {
            setErrorMessage(error.message || 'Unable to reset the password. Check the code and try again.');
            setFieldErrors(error.fieldErrors || {});
            setCode('');
            setNewPassword('');
        } finally {
            setSubmitting(false);
        }
    };

    const fieldProps = (name) => ({
        'aria-invalid': Boolean(fieldErrors[name]),
        'aria-describedby': fieldErrors[name] ? `reset-${name}-error` : undefined,
        className: fieldErrors[name] ? 'input-error' : '',
    });

    return (
        <section className="card login-card password-reset-card" aria-labelledby="password-reset-title">
            <div className="card-header-crimson">
                <div>
                    <h2 id="password-reset-title">Reset your password</h2>
                    <p className="header-sub">Request a code by email, then use it to choose a new password.</p>
                </div>
            </div>
            {errorMessage && <p className="banner banner-error" role="alert">{errorMessage}</p>}
            {successMessage && <p className="banner banner-success" role="status" aria-live="polite">{successMessage}</p>}
            {resetComplete ? (
                <div className="form-body login-form">
                    <button className="btn btn-amber" type="button" onClick={onBack}>
                        Back to sign in
                    </button>
                </div>
            ) : !requestSent ? (
                <form className="form-body login-form" onSubmit={handleRequestSubmit} noValidate>
                    <div className="form-group">
                        <label htmlFor="reset-email">Email</label>
                        <input
                            id="reset-email"
                            name="email"
                            type="email"
                            autoComplete="email"
                            value={email}
                            onChange={(event) => {
                                setEmail(event.target.value);
                                setFieldErrors((current) => ({ ...current, email: undefined }));
                            }}
                            required
                            {...fieldProps('email')}
                        />
                        {fieldErrors.email && <p className="error-text" id="reset-email-error">{fieldErrors.email}</p>}
                    </div>
                    <div className="form-actions">
                        <button className="btn btn-amber" type="submit" disabled={submitting}>
                            {submitting ? 'Sending…' : 'Send reset code'}
                        </button>
                        <button className="btn btn-outline-crimson" type="button" onClick={onBack} disabled={submitting}>
                            Back to sign in
                        </button>
                    </div>
                </form>
            ) : (
                <form className="form-body login-form" onSubmit={handleConfirmSubmit} noValidate>
                    <div className="form-group">
                        <label htmlFor="reset-confirm-email">Email</label>
                        <input
                            id="reset-confirm-email"
                            name="email"
                            type="email"
                            autoComplete="email"
                            value={email}
                            onChange={(event) => {
                                setEmail(event.target.value);
                                setFieldErrors((current) => ({ ...current, email: undefined }));
                            }}
                            required
                            {...fieldProps('email')}
                        />
                        {fieldErrors.email && <p className="error-text" id="reset-email-error">{fieldErrors.email}</p>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="reset-code">Reset code</label>
                        <input
                            id="reset-code"
                            name="code"
                            type="text"
                            autoComplete="one-time-code"
                            value={code}
                            onChange={(event) => {
                                setCode(event.target.value);
                                setFieldErrors((current) => ({ ...current, code: undefined }));
                            }}
                            required
                            {...fieldProps('code')}
                        />
                        {fieldErrors.code && <p className="error-text" id="reset-code-error">{fieldErrors.code}</p>}
                    </div>
                    <div className="form-group">
                        <label htmlFor="reset-new-password">New password</label>
                        <input
                            id="reset-new-password"
                            name="newPassword"
                            type="password"
                            autoComplete="new-password"
                            value={newPassword}
                            onChange={(event) => {
                                setNewPassword(event.target.value);
                                setFieldErrors((current) => ({ ...current, newPassword: undefined }));
                            }}
                            required
                            {...fieldProps('newPassword')}
                        />
                        {fieldErrors.newPassword && <p className="error-text" id="reset-newPassword-error">{fieldErrors.newPassword}</p>}
                    </div>
                    <div className="form-actions">
                        <button className="btn btn-amber" type="submit" disabled={submitting}>
                            {submitting ? 'Resetting…' : 'Set new password'}
                        </button>
                        <button className="btn btn-outline-crimson" type="button" onClick={() => {
                            setRequestSent(false);
                            setResetComplete(false);
                            setCode('');
                            setNewPassword('');
                            setErrorMessage('');
                            setSuccessMessage('');
                            setFieldErrors({});
                        }} disabled={submitting}>
                            Request another code
                        </button>
                    </div>
                </form>
            )}
        </section>
    );
}