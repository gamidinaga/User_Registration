export default function LandingPage({ onSignup, onLogin, onVerifyEmail }) {
    return (
        <div className="landing-page">
            <section className="landing-hero" aria-labelledby="landing-title">
                <p className="landing-eyebrow">A simple place to get started</p>
                <h1 id="landing-title">Your account. Your workspace.</h1>
                <p className="landing-intro">
                    Create your account, verify your email, and sign in to access your personal workspace.
                </p>
                <div className="landing-actions">
                    <button className="btn btn-amber" type="button" onClick={onSignup}>Create an account</button>
                    <button className="btn btn-outline-crimson" type="button" onClick={onLogin}>Log in</button>
                    <button className="btn btn-outline-crimson" type="button" onClick={onVerifyEmail}>Verify email</button>
                </div>
                <p className="landing-note">Already registered? Sign in with the username and password you chose.</p>
            </section>

            <section className="landing-section" aria-labelledby="landing-features-title">
                <div className="landing-section-heading">
                    <p className="landing-eyebrow">One portal, clear steps</p>
                    <h2 id="landing-features-title">What you can do here</h2>
                </div>
                <div className="landing-feature-grid">
                    <article className="landing-feature-card">
                        <span className="feature-number" aria-hidden="true">01</span>
                        <h3>Create your account</h3>
                        <p>Enter your details and choose the password you will use to sign in.</p>
                    </article>
                    <article className="landing-feature-card">
                        <span className="feature-number" aria-hidden="true">02</span>
                        <h3>Verify your email</h3>
                        <p>Enter the one-time code sent to your email before your first sign-in.</p>
                    </article>
                    <article className="landing-feature-card">
                        <span className="feature-number" aria-hidden="true">03</span>
                        <h3>Open your workspace</h3>
                        <p>Sign in to reach the workspace navigation and available service areas.</p>
                    </article>
                </div>
            </section>
        </div>
    );
}