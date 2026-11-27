import type { BookingResponse } from "../types/bookings";

const cacheByAuth = new Map<string, BookingResponse[]>();

export function getCachedHouseholdBookings(authHeader: string | null | undefined): BookingResponse[] {
    if (!authHeader) return [];
    return cacheByAuth.get(authHeader) ?? [];
}

export function setCachedHouseholdBookings(authHeader: string, bookings: BookingResponse[]): void {
    cacheByAuth.set(authHeader, bookings);
}