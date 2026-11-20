import React, { useState, useEffect, useCallback } from "react";
import { AuthContext } from "./authContext";
import type { UserProfileResponse } from "../types/auth";

const DEFAULT_TEST_EMAIL = "anna@example.com";
const DEFAULT_TEST_PASSWORD = "password123";

export function AuthProvider({ children }: { children: React.ReactNode }) {
    const [currentUser, setCurrentUser] = useState<UserProfileResponse | null>(null);
    const [authHeader, setAuthHeader] = useState<string | null>(null);
    const [isLoading, setIsLoading] = useState<boolean>(true);
    const [error, setError] = useState<string | null>(null);

    const fetchProfileWithHeader = useCallback(async (header: string): Promise<UserProfileResponse | null> => {
        const response = await fetch("http://localhost:8080/api/users/profile", {
            headers: {
                Authorization: header,
            },
        });

        if(!response.ok) {
            return null;
        }

        return (await response.json()) as UserProfileResponse;
    }, []);

    const login = useCallback(
        async (email: string, password: string): Promise<boolean> => {
            setIsLoading(true);
            setError(null);

            const header = `Basic ${btoa(`${email}:${password}`)}`;

            try {
                const profile = await fetchProfileWithHeader(header);
                if (!profile) {
                    setCurrentUser(null);
                    setAuthHeader(null);
                    setError("Inaccurate email or password, or necessary permissions are missing.");
                    return false;
                }

                setAuthHeader(header);
                setCurrentUser(profile);
                return true;
            } catch (err) {
                console.error("Login error:", err);
                setCurrentUser(null);
                setAuthHeader(null);
                setError("Could not reach the server during login.");
                return false;
            } finally {
                setIsLoading(false);
            }
        },
        [fetchProfileWithHeader]
    );

    const refreshProfile = useCallback(async () => {
        if (!authHeader) return;
        try {
            const profile = await fetchProfileWithHeader(authHeader);
            if (profile) {
                setCurrentUser(profile);
            }
        } catch (err) {
            console.error("Failed to refresh profile:", err);
        }
    }, [authHeader, fetchProfileWithHeader]);

    const logout = useCallback(() => {
        setCurrentUser(null);
        setAuthHeader(null);
        setError(null);
    }, []);

    useEffect(() => {
        let cancelled = false;

        async function initDefaultUser() {
            const header = `Basic ${btoa(`${DEFAULT_TEST_EMAIL}:${DEFAULT_TEST_PASSWORD}`)}`;
            try {
                const profile = await fetchProfileWithHeader(header);
                if (cancelled) return;

                if (profile) {
                    setAuthHeader(header);
                    setCurrentUser(profile);
                }
            } catch (err) {
                if (!cancelled) {
                    console.error("Initial test login failed:", err);
                }
            } finally {
                if (!cancelled) {
                    setIsLoading(false);
                }
            }
        }

        initDefaultUser();

        return () => {
            cancelled = true;
        };
    }, [fetchProfileWithHeader]);

    return(
        <AuthContext.Provider
            value={{
                currentUser,
                authHeader,
                isLoading,
                error,
                login,
                logout,
                refreshProfile,
            }}
        >
            {children}
        </AuthContext.Provider>
    );
}