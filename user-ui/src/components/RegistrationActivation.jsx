import { useState } from 'react';
import { userApi } from '../api/userApi';

export default function RegistrationActivation({ onClose, onLogin }) {
    const [email, setEmail] = useState('');
    const [code, setCode] = useState('');
    const [status, setStatus] = useState('idle');
    const [message, setMessage] = useState('');

    const handleSubmit = async (event) => {
        event.preventDefault();
        setMessage('');
        if (!email.trim() || !/^[0-9]{8}$/.test(code)) {
            setStatus('error');
            setMessage('Enter the email address used at registration and the 8-digit code from your email.');
            return;
        }

        setStatus('submitting');
        try {
            const response = await userApi.verifyEmail({ email: email.trim(), code });
            setStatus('success');
            setMessage(response.message || 'Your email is verified. You can log in whenever you are ready.');
            setCode('');
        } catch (error) {
            setStatus('error');
            setMessage(error.message || 'The verification code is invalid or expired.');
        }
    };

    const handleCodeChange = (event) => {
        setCode(event.target.value.replace(/\D/g, '').slice(0, 8));
        setStatus('idle');
        setMessage('');
    };

    return (
        <div className="card activation-card">
            <div className="card-header-crimson">
                <div>
                    <h2>{status === 'success' ? 'Email verified' : 'Verify your email'}</h2>
                    <p className="header-sub">
                        {status === 'success'
                            ? 'Your account is ready. You can log in whenever you are ready.'
                            : 'Enter the one-time verification code sent to your email. No email link is needed.'}
                    </p>
                </div>
            </div>
            {message && (
                <div className={`banner ${status === 'error' ? 'banner-error' : 'banner-success'}`} role={status === 'error' ? 'alert' : 'status'}>
                    {message}
                </div>
            )}
            {status === 'success' ? (
                <div className="form-body">
                    <div className="form-actions">
                        <button className="btn btn-amber" type="button" onClick={onLogin}>Log in</button>
                        <button className="btn btn-outline-crimson" type="button" onClick={onClose}>Back to overview</button>
                    </div>
                </div>
            ) : (
                <form className="form-body login-form" onSubmit={handleSubmit} noValidate>
                    <div className="form-group">
                        <label htmlFor="verification-email">Email address</label>
                        <input
                            id="verification-email"
                            type="email"
                            autoComplete="email"
                            value={email}
                            onChange={(event) => setEmail(event.target.value)}
                            maxLength={50}
                            required
                        />
                    </div>
                    <div className="form-group">
                        <label htmlFor="verification-code">8-digit verification code</label>
                        <input
                            id="verification-code"
                            type="text"
                            inputMode="numeric"
                            autoComplete="one-time-code"
                            value={code}
                            onChange={handleCodeChange}
                            maxLength={8}
                            pattern="[0-9]{8}"
                            aria-describedby="verification-code-help"
                            required
                        />
                        <p className="field-hint" id="verification-code-help">Check your registration email and enter the code promptly before it expires.</p>
                    </div>
                    <div className="form-actions">
                        <button className="btn btn-amber" type="submit" disabled={status === 'submitting'}>
                            {status === 'submitting' ? 'Verifying…' : 'Verify email'}
                        </button>
                        <button className="btn btn-outline-crimson" type="button" onClick={onClose}>Back to overview</button>
                    </div>
                </form>
            )}
        </div>
    );
}