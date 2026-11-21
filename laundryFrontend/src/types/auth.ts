import type { BookingResponse } from "./bookings";

export type BoardRole = "NONE" | "ADMIN" | "SUPER_ADMIN";

export interface ApartmentResponse {
    id: number;
    apartmentNumber: string;
}

export interface UserProfileResponse {
    id: number,
    name: string;
    email: string;
    userType: string | null;
    boardRole: BoardRole | null;
    parked: boolean;
    leaseStartDate: string | null;
    leaseEndDate: string | null;
    apartment: ApartmentResponse | null;
    bookings?: BookingResponse[];
}

export interface AuthContextValue {
    currentUser: UserProfileResponse | null;
    authHeader: string | null;
    isLoading: boolean;
    error: string | null;
    login: (email: string, password: string) => Promise<boolean>;
    logout: () => void;
    refreshProfile: () => Promise<void>;
}