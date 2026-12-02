import { useState, useEffect, useMemo, useRef } from "react";
import type { BookingResponse, BookingWatchResponse, LaundryRoom } from "../types/bookings";
import { useAuth } from "../hooks/useAuth";
import BookingModal from "../components/BookingModal";
import BookingDetailsModal from "../components/BookingDetailsModal";
import ConfirmCancelModal from "../components/ConfirmCancelModal";
import ConfirmUnwatchModal from "../components/ConfirmUnwatchModal";
import ToastContainer, {type ToastMessage } from "../components/ToastContainer";
import { getCachedHouseholdBookings, setCachedHouseholdBookings } from "../utils/householdBookingCache";

interface BookingPageProps {
    onNavigateToMyBookings?: () => void;
}

interface WeekDayItem {
    name: string;
    dateString: string;
    displayDate: string;
    fullDate: Date;
}

function getWeekDays(currentDate: Date) {
    const d = new Date(currentDate);
    const day = d.getDay();
    const diff = d.getDate() - day + (day === 0 ? -6 : 1);

    const monday = new Date(d.setDate(diff));
    const weekDays = [];

    for (let i = 0; i < 7; i++) {
        const nextDay = new Date(monday);
        nextDay.setDate(monday.getDate() + i);
        const year = nextDay.getFullYear();
        const month = String(nextDay.getMonth() + 1).padStart(2, '0');
        const date = String(nextDay.getDate()).padStart(2, '0');

        weekDays.push({
            name: nextDay.toLocaleDateString('en-US', { weekday: 'long' }),
            dateString: `${year}-${month}-${date}`,
            displayDate: nextDay.toLocaleDateString('en-US', { month: 'short', day: 'numeric' }),
            fullDate: new Date(nextDay)
        });
    }
    return weekDays;
}

function getTodayDateString(): string {
    const now = new Date();
    const year = now.getFullYear();
    const month = String(now.getMonth() + 1).padStart(2, '0');
    const day = String(now.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
}

const TIME_SLOTS = [
    "07:00-08:00", "08:00-09:00", "09:00-10:00", "10:00-11:00",
    "11:00-12:00", "12:00-13:00", "13:00-14:00", "14:00-15:00",
    "15:00-16:00", "16:00-17:00", "17:00-18:00", "18:00-19:00", 
    "19:00-20:00", "20:00-21:00", "21:00-22:00", "22:00-23:00"     
];

const FALLBACK_ROOMS: LaundryRoom[] = [
    { id: 1, name: "Laundry 1" },
    { id: 2, name: "Laundry 2" },
    { id: 3, name: "Laundry 3" },
    { id: 4, name: "Emergency Laundry", isEmergency: true },
]

function parseSlot(slotStr: string) {
    const [start, end] = slotStr.split("-");
    return {
        startHour: parseInt(start.split(":")[0], 10),
        endHour: parseInt(end.split(":")[0], 10)
    };
}

function getWatchKey(roomId: number, dateString: string, timeSlot: string) {
    return `${roomId}-${dateString}-${timeSlot}`;
}

function checkIsEmergencyRoom(room: LaundryRoom | undefined): boolean {
    if (!room) return false;
    return Boolean(
        room.isEmergency ||
        room.name.toLowerCase().includes("emergency")
    );
}

function formatShortBookingDate(dateString: string): string {
    const [year, month, day] = dateString.split("-").map(Number);
    if (!year || !month || !day) return dateString;
    const date = new Date(year, month - 1, day);
    return date.toLocaleDateString("en-US", {
        weekday: "short",
        day: "numeric",
        month: 'short',
    })
}

export default function BookingPage({ onNavigateToMyBookings }: BookingPageProps) {
    const { currentUser, authHeader } = useAuth();
    const isBoardAdmin = currentUser?.boardRole === "ADMIN" || currentUser?.boardRole === "SUPER_ADMIN";

    const [currentDate, setCurrentDate] = useState<Date>(new Date());
    const todayDateString = getTodayDateString();
    const [rooms, setRooms] = useState<LaundryRoom[]>(FALLBACK_ROOMS);
    const [selectedRoomId, setSelectedRoomId] = useState<number>(1);
    const [bookings, setBookings] = useState<BookingResponse[]>([]);
    const [watchedState, setWatchedState] = useState<{
        authHeaderKey: string | null;
        watches: Record<string, number>;
    }>({
        authHeaderKey: null,
        watches: {},
    });
    const [watchingKey, setWatchingKey] = useState<string | null>(null);
    const [refreshTrigger, setRefreshTrigger] = useState(0);

    const watchedBySlotKey = watchedState.authHeaderKey === authHeader ? watchedState.watches : {};
    const [localToasts, setLocalToasts] = useState<ToastMessage[]>([]);
    const [bookingError, setBookingError] = useState<string | null>(null);
    const [watchToRemove, setWatchToRemove] = useState<{
        booking: BookingResponse;
        watchId: number;
    } | null>(null);
    const toastSeqRef = useRef(0);

    const modalSeqRef = useRef(0);
    const [activeBookingModal, setActiveBookingModal] = useState<{ date: string; startSlot: string, instanceId: number; } | null>(null);
    const [selectedBooking, setSelectedBooking] = useState<BookingResponse | null>(null);
    const [movingBooking, setMovingBooking] = useState<{
        booking: BookingResponse;
        date: string;
        startSlot: string;
        initialDuration: number;
    } | null>(null);
    const [bookingToCancel, setBookingToCancel] = useState<BookingResponse | null>(null);

    const currentRoom = rooms.find((r) => r.id === selectedRoomId) ?? rooms[0];
    const activeLaundryRoomId = currentRoom?.id ?? selectedRoomId;
    const isEmergencyRoom = checkIsEmergencyRoom(currentRoom);
    const maxAllowedDuration = isEmergencyRoom ? 1 : 4;

    const [householdBookings, setHouseholdBookings] = useState<BookingResponse[]>(() =>
        getCachedHouseholdBookings(authHeader)
    );

    const weekDays = useMemo(() => {
        return getWeekDays(currentDate);
    }, [currentDate]);

    const todayDay = useMemo<WeekDayItem>(() => {
        const [year, month, day] = todayDateString.split("-").map(Number);
        const date = new Date(year, month - 1, day);
        return {
            name: date.toLocaleDateString("en-US", { weekday: "long" }),
            dateString: todayDateString,
            displayDate: date.toLocaleDateString("en-US", { month: "short", day: "numeric" }),
            fullDate: date,
        };
    }, [todayDateString])

    const displayedDays = isEmergencyRoom ? [todayDay] : weekDays;

    const setWatchedForCurrentAuth = (
        updater: (prev: Record<string, number>) => Record<string, number>
    ) => {
        setWatchedState((prev) => {
            const base = prev.authHeaderKey === authHeader ? prev.watches : {};
            return {
                authHeaderKey: authHeader,
                watches: updater(base)
            };
        });
    };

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
                    setSelectedRoomId((prev) =>
                        data.some((r) => r.id === prev) ? prev : data[0].id
                    );
                }
            } catch (error) {
                console.error("Could not fetch laundry rooms, using fallback:", error);
            }
        }

        void fetchRooms();

        return () => {
            cancelled = true;
        }
    }, [authHeader, refreshTrigger]);

    useEffect(() => {
        if (!authHeader) return;
        
        const startDate = isEmergencyRoom ? todayDateString : weekDays[0].dateString;
        const endDate = isEmergencyRoom ? todayDateString : weekDays[6].dateString;
        
        async function fetchWeekBookings() {
            try {
                const response = await fetch(
                    `http://localhost:8080/api/bookings?laundryRoomId=${activeLaundryRoomId}&start=${startDate}&end=${endDate}`,
                    {
                        headers: {
                            Authorization: authHeader!,
                        }
                    }
                );
                if (response.ok) {
                    const data: BookingResponse[] = await response.json();
                    console.log("Fetched bookings from backend:", data);
                    setBookings(data);
                } else {
                    console.error("Could not fetch bookings, status:", response.status);
                }
            } catch (error) {
                console.error("Network error:", error);
            }
        }
        void fetchWeekBookings();
    }, [currentDate, weekDays, authHeader, refreshTrigger, activeLaundryRoomId, isEmergencyRoom, todayDateString]);
    
    useEffect(() => {
        if (!authHeader) {
            return;
        }

        const activeAuthHeader = authHeader;
        let cancelled = false;

        async function fetchMyWatches() {
            try {
                const response = await fetch("http://localhost:8080/api/watches", {
                    headers: {
                        Authorization: activeAuthHeader,
                    }
                });

                if (!response.ok) {
                    console.error("Could not fetch watches, status:", response.status);
                    return;
                }

                const data: BookingWatchResponse[] = await response.json();

                if (!cancelled) {
                    const mapped: Record<string, number> = {};
                    for (const watch of data) {
                        mapped[getWatchKey(watch.laundryRoomId, watch.bookingDate, watch.timeSlot)] = watch.id;
                    }
                    setWatchedState({
                        authHeaderKey: activeAuthHeader,
                        watches: mapped,
                    });
                }
            } catch (error) {
                if (!cancelled) {
                    console.error("Network error while fetching watches:", error);
                }
            }
        }

        void fetchMyWatches();

        return () => {
            cancelled = true;
        };
    }, [authHeader, refreshTrigger]);

    useEffect(() => {
        const handleScheduleUpdated = () => {
            setRefreshTrigger((prev) => prev + 1);
        }; 

        window.addEventListener("laundry:schedule-updated", handleScheduleUpdated);
        return () => {
            window.removeEventListener("laundry:schedule-updated", handleScheduleUpdated);
        };
    }, []);

    const getBookingForCell = (dateString: string, slot: string) => {
        const cell = parseSlot(slot);
        return bookings.find(b => {
            if (b.laundryRoomId !== undefined && b.laundryRoomId !== activeLaundryRoomId) return false;
            if (b.bookingDate !== dateString) return false;
            const bSlot = parseSlot(b.timeSlot);
            return cell.startHour >= bSlot.startHour && cell.startHour < bSlot.endHour;
        });
    }

    const isCurrentWeek = () => {
        const today = new Date();
        const currentWeekDays = getWeekDays(today);
        return weekDays[0].dateString === currentWeekDays[0].dateString;
    };

    const handlePrevWeek = () => {
        if (isCurrentWeek()) return;
        const newDate = new Date(currentDate);
        newDate.setDate(newDate.getDate() - 7);
        setCurrentDate(newDate);
    };

    const handleNextWeek = () => {
        const newDate  = new Date(currentDate);
        newDate.setDate(newDate.getDate() + 7);
        setCurrentDate(newDate);
    };

    const isTimePassed = (dateString: string, slotString: string) => {
        const now = new Date();
        const [year, month, day] = dateString.split("-").map(Number);
        const { endHour } = parseSlot(slotString);

        const slotEndDate = new Date(year, month - 1, day, endHour, 0, 0, 0);
        return slotEndDate < now;
    };

    const checkCrossRoomOverlap = async (
        dateString: string,
        startHour: number,
        endHour: number,
        ignoreBookingId?: number
    ) : Promise<string | null> => {
        if (!authHeader) return null;

        const otherRooms = rooms.filter((r) => r.id !== activeLaundryRoomId);

        for (const room of otherRooms) {
            try {
                const res = await fetch(
                    `http://localhost:8080/api/bookings?laundryRoomId=${room.id}&start=${dateString}&end=${dateString}`,
                    { 
                        headers: {
                            Authorization: authHeader,
                        },
                    }
                );
                if (!res.ok) continue;

                const roomBookings: BookingResponse[] = await res.json();
                const overlapping = roomBookings.find((b) => {
                    if (ignoreBookingId && b.id === ignoreBookingId) return false;
                    if (!b.isBookedByMeOrHousehold) return false;
                    const bSlot = parseSlot(b.timeSlot);
                    return startHour < bSlot.endHour && endHour > bSlot.startHour;
                });

                if (overlapping) {
                    return `You already have an overlapping booking in ${room.name} (${overlapping.timeSlot}).`;
                }
            } catch {
               // backend validates if network response fails
            }
        }

        return null;
    };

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

    const handleConfirmBooking = async (selectedDuration: number) => {
        if (!activeBookingModal) return;
        setBookingError(null);

        if(!authHeader) {
            pushLocalToast("You must be logged in to make a booking.", "error");
            return;
        }

        const startInfo = parseSlot(activeBookingModal.startSlot);
        const endHour = startInfo.startHour + selectedDuration;

        if (endHour > 23) {
            setBookingError("Bookings cannot extend past 23:00.");
            return;
        }

        const formattedTimeSlot = `${String(startInfo.startHour).padStart(2, '0')}:00-${String(endHour).padStart(2, '0')}:00`;

        for (let h = startInfo.startHour; h < endHour; h++) {
            const checkSlot = `${String(h).padStart(2, '0')}:00-${String(h+1).padStart(2, '0')}:00`;
            const existing = getBookingForCell(activeBookingModal.date, checkSlot);
            if (existing) {
                setBookingError(`Chosen time slot conflicts with an existing booking (${existing.timeSlot})!`);
                return;
            }
        }

        if (selectedDuration > maxAllowedDuration) {
            setBookingError(`Booking ${currentRoom.name} can be at most ${maxAllowedDuration} hours(s).`);
            return;
        }

        const crossRoomError = await checkCrossRoomOverlap(
            activeBookingModal.date,
            startInfo.startHour,
            endHour
        );
        if (crossRoomError) {
            setBookingError(crossRoomError);
            return;
        }

        const apartmentId = currentUser?.apartment?.id;

        if (!apartmentId) {
            setBookingError("You do not have an aparment assigned and cannot create a booking.");
            return;
        }

        const payload = {
            bookingDate: activeBookingModal.date,
            timeSlot: formattedTimeSlot,
            apartmentId,
            laundryRoomId: activeLaundryRoomId
        };

        try {
            const response = await fetch('http://localhost:8080/api/bookings', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    Authorization: authHeader,
                },
                body: JSON.stringify(payload),
            });

            if (!response.ok) {
                const errorText = await response.text();
                setBookingError(extractErrorMessage(errorText, "Could not create booking."));
                return;
            }

            const created: BookingResponse = await response.json();
            const normalizedCreated: BookingResponse = {
                ...created,
                isBookedByMeOrHousehold: created.isBookedByMeOrHousehold ?? true,
            };
            setBookings(prev => [...prev, normalizedCreated]);
            setHouseholdBookings((prev) => {
                const exists = prev.some((b) => b.id === normalizedCreated.id);
                const next = exists
                    ? prev.map((b) => (b.id === normalizedCreated.id ? normalizedCreated: b))
                    : [...prev, normalizedCreated];
                setCachedHouseholdBookings(authHeader, next);
                return next;
            })
            setBookingError(null);
            setActiveBookingModal(null);
            pushLocalToast("Booking was made!", "success");

        } catch (error) {
            console.error("Error when booking:", error);
            setBookingError("Network error while creating booking.");
        }
    };

    const handleStartMove = (booking: BookingResponse) => {
        const parsed = parseSlot(booking.timeSlot);
        const rawDuration = parsed.endHour - parsed.startHour;
        const currentDuration = Math.min(4, Math.max(1, rawDuration));
        const startSlot = `${String(parsed.startHour).padStart(2, '0')}:00-${String(parsed.startHour + 1).padStart(2, '0')}:00`;

        setSelectedBooking(null);
        setBookingError(null);
        setMovingBooking({
            booking,
            date: booking.bookingDate,
            startSlot,
            initialDuration: currentDuration,
        });
    };

    const handleConfirmMove = async (selectedDuration: number, chosenStartSlot: string) => {
        if (!movingBooking) return;

        if (isEmergencyRoom && movingBooking.date !== todayDateString) {
            setBookingError("The emergency laundry room cannot be booked in advance. Only same-day bookings are allowed.");
            return;
        }

        if (!authHeader) {
            pushLocalToast("You must be logged in to update a booking.", "error");
            return;
        }

        const startInfo = parseSlot(chosenStartSlot);
        const endHour = startInfo.startHour + selectedDuration;

        if (endHour > 23) {
            setBookingError("Bookings cannot extend past 23:00.");
            return;
        }

        const formattedTimeSlot = `${String(startInfo.startHour).padStart(2, '0')}:00-${String(endHour).padStart(2, '0')}:00`;

        for (let h = startInfo.startHour; h < endHour; h++) {
            const cellStartHour = h;
            const conflicting = bookings.find(b => {
                if (b.id === movingBooking.booking.id) return false;
                if (b.bookingDate !== movingBooking.date) return false;
                const bSlot = parseSlot(b.timeSlot);
                return cellStartHour >= bSlot.startHour && cellStartHour < bSlot.endHour;
            });

            if (conflicting) {
                setBookingError(`Chosen time slot conflicts with an existing booking (${conflicting.timeSlot})!`);
                return;
            }
        }

        if (selectedDuration > maxAllowedDuration) {
            setBookingError(`Booking in ${currentRoom.name} can be at most ${maxAllowedDuration} hours(s).`);
            return;
        }

        const crossRoomError = await checkCrossRoomOverlap(
            movingBooking.date,
            startInfo.startHour,
            endHour,
            movingBooking.booking.id
        );
        if (crossRoomError) {
            setBookingError(crossRoomError);
            return;
        }

        const apartmentId = movingBooking.booking.apartmentId ?? currentUser?.apartment?.id;

        const payload = {
            bookingDate: movingBooking.date,
            timeSlot: formattedTimeSlot,
            apartmentId,
            laundryRoomId: activeLaundryRoomId,
        };

        try {
            const response = await fetch(`http://localhost:8080/api/bookings/${movingBooking.booking.id}`, {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json',
                    Authorization: authHeader,
                },
                body: JSON.stringify(payload),
            });

            if (!response.ok) {
                const errorText = await response.text();
                setBookingError(extractErrorMessage(errorText, "Could not update booking."));
                return;
            }

            const updated: BookingResponse = await response.json();
            setBookings(prev => prev.map(b => (b.id === updated.id ? updated : b)));
            setBookingError(null);
            setMovingBooking(null);
            pushLocalToast("Booking updated", "success");
        } catch (error) {
            console.error("Error when updating booking:", error);
            setBookingError("Network error while updating booking.");
        }
    };
    
    const handleConfirmCancel = async (bookingId: number) => {
        if(!authHeader) {
            pushLocalToast("You must be logged in to cancel a booking.", "error");
            return;
        }

        try {
            const response = await fetch(`http://localhost:8080/api/bookings/${bookingId}`, {
                method: 'DELETE',
                headers: {
                    "Content-Type": "application/json",
                    Authorization: authHeader,
                }
            });

            if (!response.ok) {
                const errorText = await response.text();
                pushLocalToast(`Could not cancel booking: ${errorText}`, "error");
                return;
            }

            setBookings((prev) => prev.filter((b) => b.id !== bookingId));
            setHouseholdBookings((prev) => {
                const next = prev.filter((b) => b.id !== bookingId);
                setCachedHouseholdBookings(authHeader, next);
                return next;
            })
            setBookingToCancel(null);
            pushLocalToast("Booking cancelled.", "success");

            window.dispatchEvent(
                new CustomEvent("laundry:self-cancelled", {
                    detail: {
                        bookingId, 
                        laundryRoomId: activeLaundryRoomId,
                    },
                })
            );
        } catch (error) {
            console.error("Error when cancelling booking:", error);
            pushLocalToast("Network error while cancelling booking.", "error");
        }
    };

    const handleToggleWatch = async (booking: BookingResponse) => {
        if (!authHeader) {
            pushLocalToast("You must be logged in to watch a booking.", "error");
            return;
        }

        const roomId = booking.laundryRoomId ?? activeLaundryRoomId;
        const key = getWatchKey(roomId, booking.bookingDate, booking.timeSlot);
        const existingWatchId = watchedBySlotKey[key];

        if (existingWatchId) {
            setWatchToRemove({ booking, watchId: existingWatchId });
            return
        }

        setWatchingKey(key);
        try {
            const response = await fetch("http://localhost:8080/api/watches", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    Authorization: authHeader,
                },
                body: JSON.stringify({
                    laundryRoomId: roomId,
                    bookingDate: booking.bookingDate,
                    timeSlot: booking.timeSlot,
                }),
            });

            if (!response.ok) {
                const errorText = await response.text();
                pushLocalToast(`Could not watch booking: ${errorText}`, "error");
                return;
            }

            const created: BookingWatchResponse = await response.json();
            setWatchedForCurrentAuth(prev => ({
                ...prev,
                [key]: created.id,
            }));
            pushLocalToast("Watch added.", "success");
        } catch (error) {
            console.error("Error adding watch:", error);
            pushLocalToast("Network error while adding watch.", "error");
        } finally {
            setWatchingKey(null);
        }
    };

    const handleConfirmUnwatch = async (watchId: number, booking: BookingResponse) => {
        if (!authHeader) {
            pushLocalToast("You must be logged in to remove a watch.", "error");
            return;
        }

        const roomId = booking.laundryRoomId ?? activeLaundryRoomId;
        const key = getWatchKey(roomId, booking.bookingDate, booking.timeSlot);
        setWatchingKey(key);
        
        try {
            const response = await fetch(`http://localhost:8080/api/watches/${watchId}`, {
                method: "DELETE",
                headers: {
                    Authorization: authHeader,
                },
            });

            if (!response.ok) {
                const errorText = await response.text();
                pushLocalToast(`Could not remove watch: ${errorText}`, "error");
                return;
            }

            setWatchedForCurrentAuth(prev => {
                const updated = { ...prev };
                delete updated[key];
                return updated;
            });
            setWatchToRemove(null);
            pushLocalToast("Watch removed.", "success");
        } catch (error) {
            console.error("Error removing watch:", error);
            pushLocalToast("Network error while removing watch.", "error");
        } finally {
            setWatchingKey(null);
        }
    }

    const pushLocalToast = (text: string, type: ToastMessage["type"]) => {
        toastSeqRef.current += 1;
        const id = `local-toast-${toastSeqRef.current}`;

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

    const handleCloseLocalToast = (id: string) => {
        setLocalToasts((prev) => prev.filter((t) => t.id !== id));
    }

    const availableWeekDates = weekDays
        .filter((d) => !isEmergencyRoom || d.dateString === todayDateString)
        .map((d) => ({
            dateString: d.dateString,
            label: `${d.name} (${d.displayDate})`,
    }))

    const moveStartSlots = movingBooking 
        ? TIME_SLOTS.filter((slot) => !isTimePassed(movingBooking.date, slot))
        : [];

    const visibleHouseholdBookings = useMemo(
        () => (authHeader ? householdBookings : []),
        [authHeader, householdBookings]
    );
    
    useEffect(() => {
        if (!authHeader) return;
        const activeAuth = authHeader;
        let cancelled = false;

        async function fetchHouseholdSummary() {
            try {
                const res = await fetch("http://localhost:8080/api/bookings", {
                    headers: {
                        Authorization: activeAuth
                    },
                });

                if (!res.ok) return;
                const data: BookingResponse[] = await res.json();
                if (!cancelled) {
                    const mineOrHousehold = data.filter((b) => Boolean(b.isBookedByMeOrHousehold));
                    setCachedHouseholdBookings(activeAuth, mineOrHousehold);
                    setHouseholdBookings(mineOrHousehold);
                }
            } catch {
                // silent fail for banner
            }
        }

        void fetchHouseholdSummary();
        return () => {
            cancelled = true;
        };
    }, [authHeader, bookingError, refreshTrigger])
    
    return (
        <div style={{ background: 'white', padding: '2rem', borderRadius: '8px', boxShadow: '0 1px 3px rgba(0,0,0,0.1)' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '1.5rem', flexWrap: 'wrap', marginBottom: '1.5rem' }}>
                <h2 style={{ margin: 0, lineHeight: 1.25, flexShrink: 0}}>{currentRoom?.name ?? "Laundry Room"} - Weekly Schedule</h2>

                {visibleHouseholdBookings.length > 0 && (
                    <div
                        style={{
                            display: 'flex',
                            justifyContent: 'space-between',
                            alignItems: 'center',
                            flexWrap: 'wrap',
                            gap: '1rem',
                            flex: '1 1 360px',
                            padding: '0.75rem 1rem',
                            borderRadius: '6px',
                            background: '#e8f0fe',
                            border: '1px solid #c6dafc',
                            color: '#174ea6',
                            fontSize: '0.88rem'
                        }}
                    >
                        <div style={{ flex: '1 1 220px', lineHeight: 1.4 }}>
                            <strong>Active household booking{visibleHouseholdBookings.length > 1 ? 's' : ''}:</strong>{' '}
                            {visibleHouseholdBookings
                                .map((b) => {
                                    const roomName = rooms.find((r) => r.id === b.laundryRoomId)?.name ?? `Room ${b.laundryRoomId ?? ''}`;
                                    return `${roomName} (${formatShortBookingDate(b.bookingDate)}, ${b.timeSlot} - ${b.userName})`;
                                })
                                .join(' • ')}
                        </div>

                        {onNavigateToMyBookings && (
                            <button
                                type="button"
                                className="ui-btn"
                                onClick={onNavigateToMyBookings}
                                style={{
                                    padding: '0.35rem 0.75rem',
                                    borderRadius: '5px',
                                    border: '1px solid #1967d2',
                                    background: 'white',
                                    color: '#1967d2',
                                    fontWeight: 600,
                                    fontSize: '0.8rem',
                                    cursor: 'pointer',
                                    flexShrink: 0,
                                    whiteSpace: 'nowrap'
                                }}
                            >
                                Manage in My Bookings
                            </button>
                        )}
                    </div>
                )}
            </div>

            <div
                style={{
                    display: 'flex',
                    flexWrap: 'wrap',
                    gap: '0.5rem',
                    marginBottom: '1.25rem',
                    paddingBottom: '0.75rem',
                    borderBottom: '1px solid #e0e0e0'
                }}
            >
                {rooms.map((room) => {
                    const isActive = room.id === activeLaundryRoomId;
                    const isEmergency = checkIsEmergencyRoom(room);
                    return (
                        <button
                            key={room.id}
                            type="button"
                            className="ui-btn"
                            onClick={() => {
                                setSelectedRoomId(room.id)
                                setBookings([]);
                                setActiveBookingModal(null);
                                setSelectedBooking(null);
                                setMovingBooking(null);
                                setBookingError(null);
                            }}
                            style={{
                                padding: '0.5rem 0.9rem',
                                fontSize: '0.85rem',
                                fontWeight: isActive ? 600 : 400,
                                background: isActive ? (isEmergency ? '#c5221f' : '#1967d2') : '#f8f9fa',
                                color: isActive ? 'white' : '#3c4043',
                                border: `1px solid ${isActive ? (isEmergency ? '#c5221f' : '#1967d2') : '#dadce0'}`,
                                borderRadius: '6px',
                                cursor: 'pointer'
                            }}
                        >
                            {room.name}
                        </button>
                    );
                })}
            </div>

            {isEmergencyRoom && (
                <div
                    style={{
                        marginBottom: '1rem',
                        padding: '0.6rem 0.9rem',
                        borderRadius: '6px',
                        background: '#fce8e6',
                        color: '#a50e0e',
                        fontSize: '0.82rem'
                    }}
                >
                    Emergency laundry room: bookings are limited to 1 hour and cannot overlap with another booking at the same date and time.
                </div>
            )}

            {isEmergencyRoom ? (
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem' }}>
                    <span style={{ fontWeight: '600', fontSize: '1rem', textTransform: 'capitalize' }}>
                        Today: {todayDay.name} ({todayDay.displayDate})
                    </span>
                    <span style={{ fontSize: '0.82rem', color: '#5f6368' }}>
                        Same-day booking only • Max 1 hour
                    </span>
                </div> 
            ) : (
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem' }}>
                    <button 
                        className="ui-btn"
                        onClick={handlePrevWeek}
                        disabled={isCurrentWeek()}
                        style={{
                            padding: '0.5rem 1rem',
                            cursor: isCurrentWeek() ? 'not-allowed' : 'pointer',
                            opacity: isCurrentWeek() ? 0.4 : 1
                        }}
                    >
                        ← Past week
                    </button>
                    <span style={{ fontWeight: '600', fontSize: '1rem' }}>
                        Week: {weekDays[0].displayDate} - {weekDays[6].displayDate}
                    </span>
                    <button 
                        className="ui-btn"
                        onClick={handleNextWeek}
                        style={{ padding: '0.5rem 1rem', cursor: 'pointer' }}
                    >
                        Next week →
                    </button>
                </div>
            )}

            <div style={{
                display: 'grid',
                gridTemplateColumns: isEmergencyRoom ? '280px 1fr' : `90px repeat(${displayedDays.length}, 1fr)`,
                gridTemplateRows: `auto repeat(${TIME_SLOTS.length}, minmax(45px, auto))`,
                gap: '1px',
                backgroundColor: '#e0e0e0',
                border: '1px solid #e0e0e0',
                borderRadius: '6px',
                overflow: 'hidden'
            }}>
                <div style={{ gridColumn: 1, gridRow: 1, background: '#f8f9fa', padding: '10px', fontWeight: 'bold', textAlign: 'center', fontSize: '0.85rem', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                    Time
                </div>
                {displayedDays.map((day, dayIndex) => (
                    <div 
                        key={day.dateString} 
                        style={{ 
                            gridColumn: dayIndex + 2, 
                            gridRow: 1, 
                            background: '#f8f9fa', 
                            padding: '10px', 
                            fontWeight: 'bold', 
                            textAlign: 'center', 
                            fontSize: '0.85rem' 
                        }}
                    >
                        <div>{day.name}</div>
                        <div style={{ fontSize: '0.75rem', color: '#666'}}>{day.displayDate}</div>
                    </div>
                ))}

                {TIME_SLOTS.map((slot, slotIndex) => (
                    <div 
                        key={slot} 
                        style={{ 
                            gridColumn: 1, 
                            gridRow: slotIndex + 2, 
                            background: 'white', 
                            padding: '8px', 
                            fontSize: '0.8rem', 
                            textAlign: 'center', 
                            color: '#666', 
                            display: 'flex', 
                            alignItems: 'center', 
                            justifyContent: 'center' 
                        }}
                    >
                        {slot}
                    </div>
                ))}

                {displayedDays.map((day, dayIndex) => 
                    TIME_SLOTS.map((slot, slotIndex) => {
                        const booking = getBookingForCell(day.dateString, slot);
                        const cell = parseSlot(slot);

                        if (booking) {
                            const bSlot = parseSlot(booking.timeSlot);
                            if (cell.startHour !== bSlot.startHour) {
                                return null;
                            }

                            const spanRows = bSlot.endHour - bSlot.startHour;
                            const canOpenDetails = Boolean(booking.isBookedByMeOrHousehold) || isBoardAdmin;
                            const isPastBooking = isTimePassed(day.dateString, booking.timeSlot);
                            const roomId = booking.laundryRoomId ?? activeLaundryRoomId;
                            const watchKey = getWatchKey(roomId, booking.bookingDate, booking.timeSlot);
                            const isWatched = Boolean(watchedBySlotKey[watchKey]);
                            const isSubmittingWatch = watchingKey === watchKey;

                            return (
                                <div 
                                    key={`${day.dateString}-${slot}`} 
                                    className="booking-slot"
                                    onClick={canOpenDetails ? () => setSelectedBooking(booking) : undefined}
                                    style={{
                                        gridColumn: dayIndex + 2,
                                        gridRow: `${slotIndex + 2} / span ${spanRows}`,
                                        background: '#fce8e6',
                                        padding: '8px',
                                        minHeight: '45px',
                                        display: 'flex',
                                        flexDirection: 'column',
                                        alignItems: 'center',
                                        justifyContent: 'center',
                                        fontSize: '0.75rem',
                                        textAlign: 'center',
                                        gap: '3px',
                                        cursor: canOpenDetails ? 'pointer' : 'default'
                                    }}
                                >
                                    <span style={{ color: '#c5221f', fontWeight: 'bold' }}>
                                        {booking.userName}
                                    </span>
                                    <span style={{ color: '#5f6368', fontSize: '0.65rem' }}>
                                        {booking.timeSlot}
                                    </span>

                                    {!booking.isBookedByMeOrHousehold && !isPastBooking && (
                                        <button
                                            type="button"
                                            className="ui-btn"
                                            disabled={isSubmittingWatch}
                                            onClick={(e) => { 
                                                e.stopPropagation();
                                                void handleToggleWatch(booking)
                                            }}
                                            style={{ 
                                                marginTop: '4px',
                                                padding: '3px 8px',
                                                fontSize: '0.65rem',
                                                background: isWatched ? '#e8f0fe' : 'white',
                                                color: isWatched ? '#1967d2' : '#3c4043',
                                                border: `1px solid ${isWatched ? '#1967d2' : '#dadce0'}`,
                                                borderRadius: '3px',
                                                cursor: isSubmittingWatch ? 'default' : 'pointer'
                                            }}
                                        >
                                            {isSubmittingWatch ? "Saving..." : isWatched ? "Watching ✓" : "Watch"}
                                        </button>
                                    )}
                                </div>
                            );
                        }

                        const hasPassed = isTimePassed(day.dateString, slot);
                        if (hasPassed) {
                            const prevSlot = slotIndex > 0 ? TIME_SLOTS[slotIndex - 1] : null;
                            const prevWasUnbookedAndPassed =
                                prevSlot !== null &&
                                !getBookingForCell(day.dateString, prevSlot) &&
                                isTimePassed(day.dateString, prevSlot);

                            if (prevWasUnbookedAndPassed) {
                                return null;
                            }

                            let spanRows = 1;
                            for (let nextIdx = slotIndex + 1; nextIdx < TIME_SLOTS.length; nextIdx++) {
                                const nextSlot = TIME_SLOTS[nextIdx];
                                if (!getBookingForCell(day.dateString, nextSlot) && isTimePassed(day.dateString, nextSlot)) {
                                    spanRows++;
                                } else {
                                    break;
                                }
                            }

                            return (
                                <div
                                    key={`${day.dateString}-${slot}`}
                                    style={{
                                        gridColumn: dayIndex + 2,
                                        gridRow: `${slotIndex + 2} / span ${spanRows}`,
                                        background: '#f1f3f4',
                                        cursor: 'default'
                                    }}
                                />
                            );
                        }

                        return (
                            <div
                                key={`${day.dateString}-${slot}`}
                                className="booking-slot"
                                onClick={() => {
                                    modalSeqRef.current += 1;
                                    setBookingError(null);
                                    setActiveBookingModal({ date: day.dateString, startSlot: slot, instanceId: modalSeqRef.current, });
                                }}
                                style={{
                                    gridColumn: dayIndex + 2,
                                    gridRow: slotIndex + 2,
                                    background: 'white',
                                    padding: '8px',
                                    display: 'flex',
                                    alignItems: 'center',
                                    justifyContent: 'center',
                                    fontSize: '0.75rem',
                                    textAlign: 'center',
                                    cursor: 'pointer'
                                }}
                            >
                                <span style={{ color: '#137333', opacity: 0.6 }}>Available</span>
                            </div>
                        );
                    })
                )}
            </div>

            {activeBookingModal && (
                <BookingModal 
                    key={`${activeBookingModal.date}-${activeBookingModal.startSlot}-${activeBookingModal.instanceId}`}    
                    date={activeBookingModal.date}
                    startSlot={activeBookingModal.startSlot}
                    maxDuration={maxAllowedDuration}
                    error={bookingError}
                    onClearError={() => setBookingError(null)}
                    onClose={() => {
                        setActiveBookingModal(null);
                        setBookingError(null);
                    }}
                    onConfirm={(duration) => void handleConfirmBooking(duration)}
                />
            )}

            {selectedBooking && (
                <BookingDetailsModal 
                    booking={selectedBooking}
                    isBoardAdmin={isBoardAdmin}
                    onClose={() => setSelectedBooking(null)}
                    onMoveClick={handleStartMove}
                    onCancelClick={(booking) => {
                        setSelectedBooking(null);
                        setBookingToCancel(booking);
                    }}
                />
            )}

            {movingBooking && (
                <BookingModal 
                    key={`${movingBooking.booking.id}-${movingBooking.date}-${movingBooking.startSlot}`}
                    date={movingBooking.date}
                    startSlot={movingBooking.startSlot}
                    title="Update booking"
                    confirmLabel="Save changes"
                    initialDuration={movingBooking.initialDuration}
                    maxDuration={maxAllowedDuration}
                    availableDates={availableWeekDates}
                    onDateChange={(newDate) => {
                        setMovingBooking(prev => (prev ? { ...prev, date: newDate } : null));
                    }}
                    availableStartSlots={moveStartSlots}
                    error={bookingError}
                    onClearError={() => setBookingError(null)}
                    onClose={() => {
                        setMovingBooking(null);
                        setBookingError(null);
                    }}
                    onConfirm={(duration, chosenStartSlot) => void handleConfirmMove(duration, chosenStartSlot)}
                />
            )}

            {bookingToCancel && (
                <ConfirmCancelModal 
                    booking={bookingToCancel}
                    onClose={() => setBookingToCancel(null)}
                    onConfirm={handleConfirmCancel}
                />
            )}

            {watchToRemove && (
                <ConfirmUnwatchModal 
                    booking={watchToRemove.booking}
                    watchId={watchToRemove.watchId}
                    onClose={() => setWatchToRemove(null)}
                    onConfirm={handleConfirmUnwatch}
                />
            )}

            <ToastContainer 
                toasts={localToasts} 
                onClose={handleCloseLocalToast}
                placement="bottom-left" 
            />
        </div>
    );
}