import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import type { BookingResponse, LaundryRoom } from "../types/bookings";
import { useAuth } from "../hooks/useAuth";
import BookingModal from "../components/BookingModal";
import ConfirmCancelModal from "../components/ConfirmCancelModal";
import ToastContainer from "../components/ToastContainer";
import type { ToastMessage } from "../components/ToastContainer";
import { getCachedHouseholdBookings, setCachedHouseholdBookings } from "../utils/householdBookingCache";

interface MyBookingsPageProps {
    onNavigateToBooking?: () => void;
}

const FALLBACK_ROOMS: LaundryRoom[] = [
    { id: 1, name: "Laundry 1" },
    { id: 2, name: "Laundry 2" },
    { id: 3, name: "Laundry 3" },
    { id: 4, name: "Emergency Laundry", isEmergency: true },
]

const TIME_SLOTS = [
    "07:00-08:00", "08:00-09:00", "09:00-10:00", "10:00-11:00",
    "11:00-12:00", "12:00-13:00", "13:00-14:00", "14:00-15:00",
    "15:00-16:00", "16:00-17:00", "17:00-18:00", "18:00-19:00", 
    "19:00-20:00", "20:00-21:00", "21:00-22:00", "22:00-23:00"     
];

function parseSlot(slotStr: string) {
    const [start, end] = slotStr.split("-");
    return {
        startHour: parseInt(start.split(":")[0], 10),
        endHour: parseInt(end.split(":")[0], 10)
    };
}

function getTodayDateString(): string {
    const now = new Date();
    const year = now.getFullYear();
    const month = String(now.getMonth() + 1).padStart(2, '0');
    const day = String(now.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
}

function getUpcomingDays(daysCount = 14) {
    const result: { dateString: string; label: string }[] = [];
    const base = new Date();
    for (let i = 0; i < daysCount; i++) {
        const d = new Date(base);
        d.setDate(base.getDate() + i);
        const year = d.getFullYear();
        const month = String(d.getMonth() + 1).padStart(2, '0');
        const day = String(d.getDate()).padStart(2, '0');
        const weekday = d.toLocaleDateString('en-US', { weekday: 'long' });
        const displayDate = d.toLocaleDateString('en-US', { day: 'numeric', month: 'short'});
        result.push({
            dateString: `${year}-${month}-${day}`,
            label: `${weekday} (${displayDate})`,
        });
    }

    return result;
}

function formatBookingDate(dateString: string): string {
    const [year, month, day] = dateString.split("-").map(Number);
    if (!year || !month || !day) return dateString;
    const date = new Date(year, month - 1, day);
    return date.toLocaleDateString('en-US', {
        weekday: 'short',
        day: 'numeric',
        month: 'short',
    });
}

const isTimePassed = (dateString: string, slotString: string): boolean => {
        const now = new Date();
        const [year, month, day] = dateString.split("-").map(Number);
        const { endHour } = parseSlot(slotString);
        const slotEndDate = new Date(year, month - 1, day, endHour, 0, 0, 0);
        return slotEndDate < now;
    };

function isBookingInProgress(bookingDate: string, timeSlot: string): boolean {
    const { startHour, endHour } = parseSlot(timeSlot);
    const [year, month, day] = bookingDate.split("-").map(Number);
    if (!year || !month || !day) return false;

    const start = new Date(year, month - 1, day, startHour, 0, 0); 
    const end = new Date(year, month - 1, day, endHour, 0, 0); 
    const now = new Date();

    return now >= start && now < end;
}

function checkIsEmergencyRoom(room: LaundryRoom | undefined, durationHours: number): boolean {
    if (room) {
        return Boolean(room.isEmergency || room.name.toLowerCase().includes("emergency"));
    }
    return durationHours === 1;
}

function extractErrorMessage(rawText: string, fallback: string): string {
        const trimmed = rawText.trim();
        if (!trimmed) return fallback;

        try {
            const parsed: unknown = JSON.parse(trimmed);
            if (typeof parsed === "object" && parsed !== null) {
                const record = parsed as { message?: unknown; error?: unknown };
                if (typeof record.message === "string" && record.message.trim()) {
                    return record.message;
                }
                if (typeof record.error === "string" && record.error.trim()) {
                    return record.error;
                }
            }
        } catch {
            // if response isn't valid JSON, fallback to raw text
        }

        return trimmed;
    }

export default function MyBookingsPage({ onNavigateToBooking }: MyBookingsPageProps) {
    const { currentUser, authHeader } = useAuth();
    const [rooms, setRooms] = useState<LaundryRoom[]>(FALLBACK_ROOMS);
    const [bookings, setBookings] = useState<BookingResponse[]>(() =>
        getCachedHouseholdBookings(authHeader)
    );
    const [loading, setLoading] = useState<boolean>(false);
    const [error, setError] = useState<string | null>(null);

    const [bookingToCancel, setBookingToCancel] = useState<BookingResponse | null>(null);
    const [movingBooking, setMovingBooking] = useState<{
        booking: BookingResponse;
        date: string;
        startSlot: string;
        initialDuration: number;
    } | null>(null);
    const [moveError, setMoveError] = useState<string | null>(null);

    const [localToasts, setLocalToasts] = useState<ToastMessage[]>([]);
    const toastSeqRef = useRef(0);
    const todayDateString = getTodayDateString();

    const pushLocalToast = (text: string, type: ToastMessage["type"]) => {
        toastSeqRef.current += 1;
        const id = `my-bookings-toast-${toastSeqRef.current}`;

        const newToast: ToastMessage = {
            id,
            text, 
            timestamp: new Date().toLocaleTimeString("sv-SE", { hour: "2-digit", minute: "2-digit" }),
            type
        };

        setLocalToasts((prev) => [...prev, newToast]);
        setTimeout(() => {
            setLocalToasts((prev) => prev.filter((t) => t.id !== id));
        }, 4000);
    };

    const roomMap = useMemo(() => {
        const map = new Map<number, LaundryRoom>();
        for (const r of rooms) {
            map.set(r.id, r);
        }
        return map;
    }, [rooms])

    useEffect(() => {
        if (!authHeader) return;
        let cancelled = false;

        async function fetchRooms() {
            try {
                const response = await fetch("http://localhost:8080/api/laundry-rooms", {
                    headers: {
                        Authorization: authHeader!,
                    },
                });

                if (!response.ok) return;

                const data: LaundryRoom[] = await response.json();
                if (!cancelled && Array.isArray(data) && data.length > 0) {
                    setRooms(data);
                }
            } catch {
                // keep fallback rooms
            }
        }

        void fetchRooms();

        return () => {
            cancelled = true;
        }
    }, [authHeader]);

    const visibleBookings = useMemo(
        () => (authHeader ? bookings : []),
        [authHeader, bookings]
    );
    
    const loadBookings = useCallback(async (withSpinner: boolean) => {
        if (!authHeader) return;

        if (withSpinner) {
            setLoading(true);
        }
        setError(null);

        try {
            const res = await fetch("http://localhost:8080/api/bookings", {
                headers: {
                    Authorization: authHeader,
                },
            });

            if (!res.ok) {
                const raw = await res.text();
                throw new Error(extractErrorMessage(raw, "Could not load your bookings."));
            }

            const data: BookingResponse[] = await res.json();
            const mineOrHousehold = data
                .filter((b) => Boolean(b.isBookedByMeOrHousehold))
                .sort((a, b) => {
                    if (a.bookingDate !== b.bookingDate) {
                        return a.bookingDate.localeCompare(b.bookingDate);
                    }
                    return parseSlot(a.timeSlot).startHour - parseSlot(b.timeSlot).startHour;
                });

                setBookings(mineOrHousehold);
                setCachedHouseholdBookings(authHeader, mineOrHousehold);
        } catch (err) {
            setError(err instanceof Error ? err.message : "Unexpected error while loading bookings.");
        } finally {
            if (withSpinner) {
                setLoading(false);
            }
        }
    }, [authHeader]);

    useEffect(() => {
        if (!authHeader) return;
        const id = window.setTimeout(() => {
            void loadBookings(true);
        }, 0);
        return () => window.clearTimeout(id);
    }, [authHeader, loadBookings]);

    useEffect(() => {
        const onUpdated = () => void loadBookings(false);
        window.addEventListener("laundry:schedule-updated", onUpdated);
        return () => window.removeEventListener("laundry:schedule-updated", onUpdated);
    }, [loadBookings]);

    const handleConfirmCancel = async (bookingId: number) => {
        if(!authHeader) return;

        try {
            const res = await fetch(`http://localhost:8080/api/bookings/${bookingId}`, {
                method: 'DELETE',
                headers: {
                    "Content-Type": "application/json",
                    Authorization: authHeader,
                }
            });

            if (!res.ok) {
                const raw = await res.text();
                pushLocalToast(extractErrorMessage(raw, "Could not cancel booking."), "error");
                return;
            }

            setBookings((prev) => {
                const updated = prev.filter((b) => b.id !== bookingId);
                setCachedHouseholdBookings(authHeader, updated);
                return updated;
            });
            setBookingToCancel(null);
            pushLocalToast("Booking cancelled.", "success");
            window.dispatchEvent(new Event("laundry:schedule-updated"));
        } catch {
            pushLocalToast("Network error while cancelling booking.", "error");
        }
    };

    const handleStartMove = (booking: BookingResponse) => {
        const parsed = parseSlot(booking.timeSlot);
        const duration = Math.min(4, Math.max(1, parsed.endHour - parsed.startHour));
        const startSlot = `${String(parsed.startHour).padStart(2, '0')}:00-${String(parsed.startHour + 1).padStart(2, '0')}:00`;
    
        setMoveError(null);
        setMovingBooking({
            booking,
            date: booking.bookingDate,
            startSlot,
            initialDuration: duration,
        });
    };

    const handleConfirmMove = async (selectedDuration: number, chosenStartSlot: string) => {
            if (!movingBooking || !authHeader) return;
    
            const room = movingBooking.booking.laundryRoomId
                ? roomMap.get(movingBooking.booking.laundryRoomId)
                : undefined;
            const isEmergency = checkIsEmergencyRoom(room, selectedDuration);
            const maxDuration = isEmergency ? 1 : 4;
    
            if (isEmergency && movingBooking.date !== todayDateString) {
                setMoveError("The emergency laundry room only allows same-day bookings.");
                return;
            }

            const startInfo = parseSlot(chosenStartSlot);
            const endHour = startInfo.startHour + selectedDuration;

            if (endHour > 23) {
                setMoveError("Bookings cannot extend past 23:00.");
                return;
            }

            if (selectedDuration > maxDuration) {
                setMoveError(`Bookings in this room can be at most ${maxDuration} hour(s)`);
                return;
            }
    
            const formattedTimeSlot = `${String(startInfo.startHour).padStart(2, '0')}:00-${String(endHour).padStart(2, '0')}:00`;
            const apartmentId = movingBooking.booking.apartmentId ?? currentUser?.apartment?.id;

            try {
                const res = await fetch(`http://localhost:8080/api/bookings/${movingBooking.booking.id}`, {
                    method: 'PUT',
                    headers: {
                        'Content-Type': 'application/json',
                        Authorization: authHeader,
                    },
                    body: JSON.stringify({
                        bookingDate: movingBooking.date,
                        timeSlot: formattedTimeSlot,
                        apartmentId,
                        laundryRoomId: movingBooking.booking.laundryRoomId ?? 1,
                    }),
                });
    
                if (!res.ok) {
                    const raw = await res.text();
                    setMoveError(extractErrorMessage(raw, "Could not update booking."));
                    return;
                }
    
                const updated: BookingResponse = await res.json();
                setBookings(prev => {
                    const next = prev.map(b => (b.id === updated.id ? updated : b));
                    setCachedHouseholdBookings(authHeader, next);
                    return next;
                });
                setMovingBooking(null);
                setMoveError(null);
                pushLocalToast("Booking updated", "success");
                window.dispatchEvent(new Event("laundry:schedule-updated"));
            } catch {
                setMoveError("Network error while updating booking.");
            }
        };

        const quotaSummary = useMemo(() => {
            const totalActive = visibleBookings.length;
            const emergencyCount = visibleBookings.filter((b) => {
                const { startHour, endHour } = parseSlot(b.timeSlot);
                const room = b.laundryRoomId ? roomMap.get(b.laundryRoomId) : undefined;
                return checkIsEmergencyRoom(room, endHour - startHour);
            }).length;
            const standardCount  = totalActive - emergencyCount;
            const inProgressCount = visibleBookings.filter((b) =>
                isBookingInProgress(b.bookingDate, b.timeSlot)
            ).length;

            return { totalActive, emergencyCount, standardCount, inProgressCount };
        }, [visibleBookings, roomMap]);

        const movingRoom = movingBooking?.booking.laundryRoomId
            ? roomMap.get(movingBooking.booking.laundryRoomId)
            : undefined;
        const movingIsEmergency = movingBooking
            ? checkIsEmergencyRoom(movingRoom, movingBooking.initialDuration)
            : false;
        const upcomingDates = useMemo(() => getUpcomingDays(14), []);
        const availableMoveDates = movingIsEmergency
            ? upcomingDates.filter((d) => d.dateString === todayDateString)
            : upcomingDates;
        const moveStartSlots = movingBooking
            ? TIME_SLOTS.filter((slot) => !isTimePassed(movingBooking.date, slot))
            : [];
    
    return (
        <div style={{ background: 'white', padding: '2rem', borderRadius: '8px', boxShadow: '0 1px 3px rgba(0,0,0,0.1)' }}>
            <div
                style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    gap: '1rem',
                    flexWrap: 'wrap',
                    marginBottom: '1.25rem'
                }}
            >
                <div>
                    <h2 style={{ margin: 0 }}>My Bookings</h2>
                    <p style={{ margin: '0.25rem 0 0 0', color: '#5f6368', fontSize: '0.92rem' }}>
                        Active and upcoming bookings shared across your household quota.
                    </p>
                </div>

                {onNavigateToBooking && (
                    <button
                        type="button"
                        className="ui-btn"
                        onClick={onNavigateToBooking}
                        style={{
                            padding: '0.55rem',
                            borderRadius: '6px',
                            border: 'none',
                            background: '#1967d2',
                            color: 'white',
                            fontWeight: 600,
                            fontSize: '0.86rem',
                            cursor: 'pointer'
                        }}
                    >
                        Go to booking schedule
                    </button>
                )}
            </div>

            <div
                style={{
                    display: 'flex',
                    gap: '1rem',
                    flexWrap: 'wrap',
                    padding: '0.8rem 1rem',
                    borderRadius: '6px',
                    background: '#f8f9fa',
                    border: '1px solid #e0e0e0',
                    marginBottom: '1.25rem',
                    fontSize: '0.86rem'
                }}
            >
                <div>
                    <strong>Household active: {quotaSummary.totalActive}</strong>
                </div>
                <span style={{ color: '#dadce0'}}>|</span>
                <div>
                    <strong>Standard: {quotaSummary.standardCount}</strong>
                </div>
                <span style={{ color: '#dadce0'}}>|</span>
                <div>
                    <strong>Emergency: {quotaSummary.emergencyCount}</strong>
                </div>
                {quotaSummary.inProgressCount > 0 && (
                    <>
                        <span style={{ color: '#dadce0'}}>|</span>
                        <div style={{ color: '#137333', fontWeight: 600}}>
                            In progress: {quotaSummary.inProgressCount}
                        </div>
                    </>
                )}
            </div>

            {error && (
                <div
                    style={{
                        marginBottom: '1rem',
                        padding: '0.7rem 0.95rem',
                        borderRadius: '6px',
                        background: '#fce8e6',
                        color: '#a50e0e',
                        fontSize: '0.86rem'
                    }}
                >
                    {error}
                </div>
            )}

            {loading ? (
                <p style={{ color: '#5f6368' }}>Loading household bookings...</p>
            ) : visibleBookings.length === 0 ? (
                <div
                    style={{
                        padding: '2rem',
                        textAlign: 'center',
                        border: '1px dashed #dadce0',
                        borderRadius: '8px',
                        color: '#5f6368'
                    }}
                >
                    <p style={{ marginTop: 0, marginBottom: '1rem' }}>
                        Your household currently has no active or upcoming bookings.
                    </p>
                    {onNavigateToBooking && (
                        <button
                            type="button"
                            className="ui-btn"
                            onClick={onNavigateToBooking}
                            style={{
                                padding: '0.5rem 0.95rem',
                                borderRadius: '6px',
                                border: '1px solid #1967d2',
                                background: 'white',
                                color: '#1967d2',
                                fontWeight: 600,
                                fontSize: '0.85rem',
                                cursor: 'pointer'
                            }}
                        >
                            Book a laundry slot.
                        </button>
                    )}
                </div>
            ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
                    {visibleBookings.map((booking) => {
                        const room = booking.laundryRoomId
                            ? roomMap.get(booking.laundryRoomId)
                            : undefined;
                        const roomName = room?.name ?? `Laundry Room ${booking.laundryRoomId ?? ""}`.trim();
                        const { startHour, endHour } = parseSlot(booking.timeSlot);
                        const durationHours = Math.max(1, endHour - startHour);
                        const isEmergency = checkIsEmergencyRoom(room, durationHours);
                        const inProgress = isBookingInProgress(booking.bookingDate, booking.timeSlot);
                        const isBookedByCurrentUser =
                            currentUser?.name &&
                            booking.userName?.toLowerCase() === currentUser.name.toLowerCase();
                        
                        return (
                            <div
                                key={booking.id}
                                style={{
                                    display: 'flex',
                                    justifyContent: 'space-between',
                                    alignItems: 'center',
                                    gap: '1rem',
                                    flexWrap: 'wrap',
                                    padding: '1rem 1.15rem',
                                    borderRadius: '8px',
                                    border: '1px solid #e0e0e0',
                                    background: inProgress ? '#f6fbf7' : '#ffffff'
                                }}
                            >
                                <div style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                                    <div
                                        style={{
                                            display: 'flex',
                                            alignItems: 'center',
                                            gap: '0.5rem',
                                            flexWrap: 'wrap'
                                        }}
                                    >
                                        <strong style={{ fontSize: '1rem' }}>{roomName}</strong>

                                        <span
                                            style={{
                                                padding: '0.15rem 0.55rem',
                                                borderRadius: '999px',
                                                fontSize: '0.75rem',
                                                fontWeight: 600,
                                                background: isEmergency ? '#fce8e6' : '#e8f0fe',
                                                color: isEmergency ? '#a50e0e' : '#1967d2'
                                            }}
                                        >
                                            {isEmergency ? "Emergency" : "Standard"} • {durationHours}h
                                        </span>

                                        {inProgress && (
                                            <span
                                                style={{
                                                    padding: '0.15rem 0.55rem',
                                                    borderRadius: '999px',
                                                    fontSize: '0.75rem',
                                                    fontWeight: 600,
                                                    background: '#e6f4ea',
                                                    color: '#137333'
                                                }}
                                            >
                                                In progress
                                            </span>
                                        )}
                                    </div>

                                    <div style={{ fontSize: '0.9rem', color: '#202124'}}>
                                        {formatBookingDate(booking.bookingDate)} •{" "}
                                        <strong>{booking.timeSlot}</strong>
                                    </div>

                                    <div style={{ fontSize: '0.82rem', color: '#5f6368'}}>
                                        Booked by:{" "}
                                        <strong>
                                            {booking.userName ?? "Household member"}
                                        </strong>{" "}
                                        {isBookedByCurrentUser ? "(You)" : "(Household)"}
                                    </div>
                                </div>

                                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                                    {!isEmergency && (
                                        <button
                                            type="button"
                                            className="ui-btn"
                                            onClick={() => handleStartMove(booking)}
                                            style={{
                                                padding: '0.45rem 0.85rem',
                                                borderRadius: '6px',
                                                border: '1px solid #dadce0',
                                                background: 'white',
                                                color: '#3c4043',
                                                fontWeight: 600,
                                                fontSize: '0.84rem',
                                                cursor: 'pointer'
                                            }}
                                        >
                                            Update booking
                                        </button>
                                    )}

                                    <button
                                        type="button"
                                        className="ui-btn"
                                        onClick={() => setBookingToCancel(booking)}
                                        style={{
                                            padding: '0.45rem 0.85rem',
                                            borderRadius: '6px',
                                            border: '1px solid #d93025',
                                            background: 'white',
                                            color: '#d93025',
                                            fontWeight: 600,
                                            fontSize: '0.84rem',
                                            cursor: 'pointer'
                                        }}
                                    >
                                        Cancel booking
                                    </button>
                                </div>
                            </div>
                        );
                    })}
                </div>
            )}

            {movingBooking && (
                <BookingModal 
                    key={`${movingBooking.booking.id}-${movingBooking.date}-${movingBooking.startSlot}`}
                    date={movingBooking.date}
                    startSlot={movingBooking.startSlot}
                    title="Update booking"
                    confirmLabel="Save changes"
                    initialDuration={movingBooking.initialDuration}
                    maxDuration={movingIsEmergency ? 1 : 4}
                    availableDates={availableMoveDates}
                    onDateChange={(newDate) =>
                        setMovingBooking((prev) => (prev ? { ...prev, date: newDate } : null))
                    }
                    availableStartSlots={moveStartSlots}
                    error={moveError}
                    onClearError={() => setMoveError(null)}
                    onClose={() => {
                        setMovingBooking(null);
                        setMoveError(null);
                    }}
                    onConfirm={(duration, chosenStartSlot) =>
                        void handleConfirmMove(duration, chosenStartSlot)
                    }
                />
            )}

            {bookingToCancel && (
                <ConfirmCancelModal 
                    booking={bookingToCancel}
                    onClose={() => setBookingToCancel(null)}
                    onConfirm={handleConfirmCancel}
                />
            )}

            <ToastContainer 
                toasts={localToasts}
                onClose={(id) => setLocalToasts((prev) => prev.filter((t) => t.id !== id))}
                placement="bottom-left"
            />
        </div>
    );
}