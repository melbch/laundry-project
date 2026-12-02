import { useState } from "react";
import type { FormEvent } from "react";

interface LoginPageProps {
    onLogin: (email: string, password: string) => Promise<boolean>;
    isLoading: boolean;
    error: string | null;
    onSuccess?: () => void;
}

export default function LoginPage({ 
    onLogin,
    isLoading,
    error,
    onSuccess
}: LoginPageProps) {
    const [email, setEmail ] = useState<string>("");
    const [password, setPassword] = useState<string>("");
    const [localError, setLocalError] = useState<string | null>(null);

    async function handleSubmit(e: FormEvent<HTMLFormElement>): Promise<void> {
        e.preventDefault();
        setLocalError(null);

        const trimmedEmail = email.trim();
        if (!trimmedEmail || !password) {
            setLocalError("Fill in both email and password.");
            return;
        }

        const ok = await onLogin(trimmedEmail, password);
        if (ok) {
            onSuccess?.();
        }
    }

    const displayedError = localError || error;

    return (
        <div
            style={{
                minHeight: '100vh',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                padding: '1.5rem',
                backgroundColor: '#f4f4f9',
                fontFamily: 'system-ui, --apple-system, sans-serif'
            }}
        >
            <form 
                onSubmit={handleSubmit} 
                style={{ 
                    width: "100%",
                    maxWidth: '380px',
                    backgroundColor: '#ffffff',
                    padding: '2rem',
                    borderRadius: "12px",
                    border: '1px solid #e5e7eb',
                    boxShadow: '0 10px 25px rgba(15, 23, 42, 0.06)', 
                    display: 'grid', 
                    gap: '1rem'
                }}
            >
                <div style={{ display: 'grid', gap: '0.25rem' }}>
                    <h1 
                        style={{
                            margin: 0,
                            fontSize: '1.5rem',
                            fontWeight: 600,
                            color: '#111827'
                        }}
                    >
                        Log in
                    </h1>
                </div>

                <label 
                    style={{ 
                        display: 'grid', 
                        gap: '0.35rem',
                        fontSize: '0.875rem',
                        fontWeight: 500,
                        color: '#374151'
                    }}
                >
                    Email
                    <input 
                        type="email"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        required
                        autoComplete="username"
                        placeholder="name@example.se"
                        style={{
                            padding: '0.6rem 0.75rem',
                            borderRadius: '8px',
                            border: '1px solid #d1d5db',
                            fontSize: '0.95rem',
                            color: '#111827',
                            outline: 'none'
                        }}
                    />
                </label>

                <label 
                    style={{ 
                        display: 'grid', 
                        gap: '0.35rem',
                        fontSize: '0.875rem',
                        fontWeight: 500,
                        color: '#374151'
                    }}
                >
                    Password
                    <input 
                        type="password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        required
                        autoComplete="current-password"
                        placeholder="••••••••"
                        style={{
                            padding: '0.6rem 0.75rem',
                            borderRadius: '8px',
                            border: '1px solid #d1d5db',
                            fontSize: '0.95rem',
                            color: '#111827',
                            outline: 'none'
                        }}
                    />
                </label>

                {displayedError && (
                    <p 
                        style={{ 
                            padding: '0.65rem 0.75rem',
                            borderRadius: '8px',
                            backgroundColor: '#fef2f2',
                            border: '1px solid #fecaca',
                            color: '#b91c1c', 
                            fontSize: '0.875rem'
                        }}
                    >
                        {displayedError}
                    </p>
                )}

                <button 
                    type="submit"
                    className="ui-btn"
                    disabled={isLoading}
                    style={{ 
                        marginTop: '0.25rem', 
                        padding: '0.7rem 1rem',
                        borderRadius: '8px',
                        border: 'none',
                        backgroundColor: isLoading ? '#93c5fd' : '#2563eb',
                        color: '#ffffff',
                        fontSize: '0.95rem',
                        fontWeight: 600,
                        cursor: isLoading ? 'not-allowed' : 'pointer'
                    }}
                >
                    {isLoading ? 'Logging in...' : 'Log in'}
                </button>
            </form>
        </div>
    )
}