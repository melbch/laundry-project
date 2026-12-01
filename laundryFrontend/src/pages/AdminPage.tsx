import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useAuth } from "../hooks/useAuth";
import type { ApartmentResponse, BoardRole, UserProfileResponse } from "../types/auth";
import type { BookingResponse, LaundryRoom } from "../types/bookings";
import { getCachedHouseholdBookings, setCachedHouseholdBookings } from "../utils/householdBookingCache";
import ToastContainer from "../components/ToastContainer";
import type { ToastMessage } from "../components/ToastContainer";
import ConfirmCancelModal from "../components/ConfirmCancelModal";
import { UserFormModal } from "../components/UserFormModal";
import type { UserFormState } from "../components/UserFormModal";
import { ConfirmDeleteUserModal } from "../components/ConfirmDeleteUserModal";

export type UserType = 'RESIDENT' | 'SUBTENANT' | (string & {});

export interface AdminUserItem extends Omit<UserProfileResponse, 'boardRole' | 'apartment'> {
    id: number;
    name: string;
    email: string;
    boardRole: BoardRole | null;
    apartmentId?: number | null;
    apartmentNumber?: string | null;
    apartment?: ApartmentResponse | null;
    userType: UserType;
    parked: boolean;
}

export interface AdminApartmentItem {
    id: number;
    apartmentNumber: string;
    residentsCount?: number;
    subtenantsCount?: number;
    parkedCount?: number;
    hasActiveOrUpcomingBooking?: boolean;
    activeBookingsCount?: number;
}

interface AdminRoomItem extends LaundryRoom {
    isOpen?: boolean;
    active?: boolean;
    isActive?: boolean;
}

type AdminTab = 'bookings' | 'users' | 'apartments' | 'rooms';
type BookingScope = 'active' | 'history';

const API_BASE = "http://localhost:8080/api";

function parseSlotEndHour(timeSlot: string): number {
    const parts = timeSlot.split("-");
    const endPart = parts[1] ?? parts[0] ?? "00:00";
    const hour = parseInt(endPart.split(":")[0], 10);
    return Number.isNaN(hour) ? 24: hour;
}

function isBookingActiveOrUpcoming(booking: BookingResponse, now: Date = new Date()): boolean {
    const [year, month, day] = booking.bookingDate.split("-").map(Number);
    if (!year || !month || !day) return true;
    const endHour = parseSlotEndHour(booking.timeSlot);
    const slotEnd = new Date(year, month -1, day, endHour, 0 , 0, 0);
    return slotEnd > now;
}

function getRoomIsOpen(room: AdminRoomItem): boolean {
    if (typeof room.isOpen === 'boolean') return room.isOpen;
    if (typeof room.active === 'boolean') return room.active;
    if (typeof room.isActive === 'boolean') return room.isActive;
    return true;
}

function getLocalTodayIso(): string {
    const now = new Date();
    const year = now.getFullYear();
    const month = String(now.getMonth() + 1).padStart(2, '0');
    const day = String(now.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
}

function isExpiredSubtenant(user: AdminUserItem, todayIso = getLocalTodayIso()): boolean {
    const isSubtenant = String(user.userType ?? '').toUpperCase() === 'SUBTENANT';
    return Boolean(isSubtenant && user.leaseEndDate && user.leaseEndDate < todayIso);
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

    async function parseJsonOrThrow<T>(res: Response, label: string): Promise<T> {
        if (res.status === 304) {
            return [] as unknown as T;
        }

        const text = await res.text();
        if (!res.ok) {
            throw new Error(`${label}: HTTP ${res.status} - ${text.slice(0, 120)}`);
        }

        if (!text.trim()) {
            return [] as unknown as T;
        }

        try {
            return JSON.parse(text) as T;
        } catch {
            throw new Error(
                `${label} (${res.url}) did not return JSON (HTTP ${res.status}): ${text.slice(0, 100)}`
            );
        }
    }

function emptyUserForm (apartments: AdminApartmentItem[] = []): UserFormState {
    return {
        name: '',
        email: '',
        password: '',
        userType: 'RESIDENT',
        boardRole: 'NONE',
        apartmentId: apartments[0]?.id != null ? String(apartments[0].id) : '',
        parked: false,
        leaseStartDate: '',
        leaseEndDate: '',
    };
}

export default function AdminPage() {
    const { currentUser, authHeader } = useAuth();

    const viewerBoardRole: BoardRole = currentUser?.boardRole ?? 'NONE';
    const isSuperAdmin = viewerBoardRole === 'SUPER_ADMIN';
    const hasAdminAccess = viewerBoardRole === 'ADMIN' || viewerBoardRole === 'SUPER_ADMIN';

    const [activeTab, setActiveTab] = useState<AdminTab>("bookings");

    //Bookings state
    const [bookingScope, setBookingScope] = useState<BookingScope>("active");
    const [bookings, setBookings] = useState<BookingResponse[]>(() =>
        getCachedHouseholdBookings(authHeader)
    );
    const [historyBookings, setHistoryBookings] = useState<BookingResponse[]>([]);
    const [bookingDateFilter, setBookingDayFilter] = useState<string>("");
    const [bookingRoomFilter, setBookingRoomFilter] = useState<string>("ALL");
    const [bookingApartmentFilter, setBookingApartmentFilter] = useState<string>("");
    const [bookingToCancel, setBookingToCancel] = useState<BookingResponse | null>(null);

    //Users state
    const [users, setUsers] = useState<AdminUserItem[]>([]);
    const [userSearch, setUserSearch] = useState<string>("");
    const [userTypeFilter, setUserTypeFilter] = useState<string>("ALL");
    const [boardRoleFilter, setBoardRoleFilter] = useState<string>("ALL");
    const [parkedFilter, setParkedFilter] = useState<string>("ALL");
    const [onlyUsersWithActiveBooking, setOnlyUsersWithActiveBooking] = useState<boolean>(false);

    const [userModalMode, setUserModalMode] = useState<'create' | 'edit' | null>(null);
    const [userForm, setUserForm] = useState<UserFormState>(emptyUserForm);
    const [savingUser, setSavingUser] = useState(false);
    const [userToDelete, setUserToDelete] = useState<AdminUserItem | null>(null);
    const [deletingUser, setDeletingUser] = useState(false);

    //Apartments state
    const [apartments, setApartments] = useState<AdminApartmentItem[]>([]);
    const [apartmentSearch, setApartmentSearch] = useState<string>("");
    const [onlyApartmentsWithBooking, setOnlyApartmentsWithBooking] = useState<boolean>(false);
    const [onlyApartmentsWithSubtenant, setOnlyApartmentsWithSubtenant] = useState<boolean>(false);
    const [onlyApartmentsWithParked, setOnlyApartmentsWithParked] = useState<boolean>(false);
    const [expandedApartmentIds, setExpandedApartmentIds] = useState<Set<number>>(() => new Set());
    const [newApartmentNumber, setNewApartmentNumber] = useState<string>("");

    //Rooms state
    const [rooms, setRooms] = useState<AdminRoomItem[]>([]);
    const [roomStatusFilter, setRoomStatusFilter] = useState<string>("ALL");
    const [newRoomName, setNewRoomName] = useState<string>("");
    const [newRoomIsEmergency, setNewRoomIsEmergency] = useState<boolean>(false);

    const [loading, setLoading] = useState<boolean>(false);
    const [error, setError] = useState<string | null>(null);
    const [toasts, setToasts] = useState<ToastMessage[]>([]);
    const toastSeqRef = useRef(0);

    const pushToast = useCallback((text: string, type: ToastMessage["type"]) => {
        toastSeqRef.current += 1;
        const id = `admin-toast-${toastSeqRef.current}`;

        setToasts((prev) => [
            ...prev,
            {
                id,
                text, 
                type,
                timestamp: new Date().toLocaleTimeString("sv-SE", {
                    hour: "2-digit",
                    minute: "2-digit",
                }),
            },
        ]);
        window.setTimeout(() => {
            setToasts((prev) => prev.filter((t) => t.id !== id));
        }, 4000);
    }, []);

    const reloadAdminData = useCallback(async () => {
        if (!authHeader || !hasAdminAccess) return;

        const requestInit: RequestInit = {
            headers: { Authorization: authHeader },
            cache: "no-store",
        };

        setLoading(true);
        setError(null);

        try {
            const [bookingsRes, historyRes, roomsRes, usersRes, apartmentsRes] =
                await Promise.all([
                    fetch(`${API_BASE}/bookings`, requestInit),
                    fetch(`${API_BASE}/bookings/history`, requestInit),
                    fetch(`${API_BASE}/laundry-rooms`, requestInit),
                    fetch(`${API_BASE}/admin/users`, requestInit),
                    fetch(`${API_BASE}/admin/apartments`, requestInit),
                ]);

            const [bData, hData, rData, uData, aData] =
                await Promise.all([
                    parseJsonOrThrow<BookingResponse[]>(bookingsRes, 'Bookings'),
                    parseJsonOrThrow<BookingResponse[]>(historyRes, 'History'),
                    parseJsonOrThrow<AdminRoomItem[]>(roomsRes, 'Rooms'),
                    parseJsonOrThrow<AdminUserItem[]>(usersRes, 'Users'),
                    parseJsonOrThrow<AdminApartmentItem[]>(apartmentsRes, 'Apartments'),
            ]);

            setBookings(bData);
            setHistoryBookings(hData);
            setRooms(rData);
            setUsers(uData);
            setApartments(aData);
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Could not load admin data.');
        } finally {
            setLoading(false);
        }
    }, [authHeader, hasAdminAccess]);

    useEffect(() => {
        if (!authHeader || !hasAdminAccess) return;

        let cancelled = false;
        const requestInit: RequestInit = {
            headers: { Authorization: authHeader },
            cache: "no-store",
        };

        const runInitialLoad = async () => {
            await Promise.resolve();
            if (cancelled) return;

            setLoading(true);
            setError(null);

            try {
                const [bookingsRes, historyRes, roomsRes, usersRes, apartmentsRes] =
                    await Promise.all([
                        fetch(`${API_BASE}/bookings`, requestInit),
                        fetch(`${API_BASE}/bookings/history`, requestInit),
                        fetch(`${API_BASE}/laundry-rooms`, requestInit),
                        fetch(`${API_BASE}/admin/users`, requestInit),
                        fetch(`${API_BASE}/admin/apartments`, requestInit),
                    ]);

                if (cancelled) return;
                
                const [bData, hData, rData, uData, aData] =
                    await Promise.all([
                        parseJsonOrThrow<BookingResponse[]>(bookingsRes, 'Bookings'),
                        parseJsonOrThrow<BookingResponse[]>(historyRes, 'History'),
                        parseJsonOrThrow<AdminRoomItem[]>(roomsRes, 'Rooms'),
                        parseJsonOrThrow<AdminUserItem[]>(usersRes, 'Users'),
                        parseJsonOrThrow<AdminApartmentItem[]>(apartmentsRes, 'Apartments'),
                    ]);

                if (cancelled) return;
                setBookings(bData);
                setHistoryBookings(hData);
                setRooms(rData);
                setUsers(uData);
                setApartments(aData);
            } catch (err) {
                if (!cancelled) { 
                    setError(err instanceof Error ? err.message : 'Could not load admin data.');
                }
            } finally {
                if (!cancelled) {
                    setLoading(false);
                }
            }
        }; 

        void runInitialLoad(); 
            
        return () => {
            cancelled = true;
        };
    }, [authHeader, hasAdminAccess]);

    const superAdminCount = useMemo(
        () => users.filter((u) => u.boardRole === "SUPER_ADMIN").length,
        [users]
    );

    const todayIso = getLocalTodayIso();

    const expiredSubtenantCount = useMemo(
        () => users.filter((u) => isExpiredSubtenant(u, todayIso)).length,
        [users, todayIso]
    );

    const activeBookingUserIds = useMemo(() => {
        const set = new Set<number>();
        for (const b of bookings) {
            if (isBookingActiveOrUpcoming(b) && b.userId != null) {
                set.add(b.userId);
            }
        }
        return set;
    }, [bookings]);

    const activeBookingApartmentIds = useMemo(() => {
        const set = new Set<number>();
        for (const b of bookings) {
            if (isBookingActiveOrUpcoming(b) && b.apartmentId != null) {
                set.add(b.apartmentId);
            }
        }
        return set;
    }, [bookings]);

    const activeBookingsByRoomId = useMemo(() => {
        const map = new Map<number, BookingResponse[]>();
        for (const b of bookings) {
            if (!isBookingActiveOrUpcoming(b) || b.laundryRoomId == null) continue;
            const current = map.get(b.laundryRoomId) ?? [];
            current.push(b);
            map.set(b.laundryRoomId, current);
        }
        return map;
    }, [bookings]);

    const displayedBookings = useMemo(() => {
        const source = bookingScope === 'active' ? bookings : historyBookings;
        const filtered = source.filter((b) => {
            if (bookingDateFilter && b.bookingDate !== bookingDateFilter) return false;
            if (bookingRoomFilter !== "ALL" && String(b.laundryRoomId ?? "") !== bookingRoomFilter) {
                return false;
            }
            if (bookingApartmentFilter.trim()) {
                const query = bookingApartmentFilter.trim().toLowerCase();
                const aptMatch =
                    String(b.apartmentNumber ?? "").toLowerCase().includes(query) ||
                    String(b.apartmentId ?? "").includes(query);
                if (!aptMatch) return false;
            }
            return true;
        });

        return [...filtered].sort((a,b) => {
            const dateCompare = String(b.bookingDate ?? "").localeCompare(String(a.bookingDate ?? ""));
            if (dateCompare !== 0) return dateCompare;
            
            const startA = String(a.timeSlot ?? "").split("-")[0].trim();
            const startB = String(b.timeSlot ?? "").split("-")[0].trim();
            return startB.localeCompare(startA);
        });
    }, [
        bookingScope,
        bookings,
        historyBookings,
        bookingDateFilter,
        bookingRoomFilter,
        bookingApartmentFilter,
    ]);

    const bookingsCountForSelectedData = useMemo(() => {
        if (!bookingDateFilter) return displayedBookings.length;
        return displayedBookings.filter((b) => b.bookingDate === bookingDateFilter).length;
    }, [displayedBookings, bookingDateFilter]);

    const filteredUsers = useMemo(() => {
        return users.filter((u) => {
            if (userSearch.trim()) {
                const q = userSearch.trim().toLowerCase();
                const matchesName = u.name.toLowerCase().includes(q);
                const matchesEmail = u.email.toLowerCase().includes(q);
                const matchesApt = String(u.apartmentNumber ?? u.apartmentId ?? "").toLowerCase().includes(q);
                if (!matchesName && !matchesEmail && !matchesApt) return false;
            }
            if (userTypeFilter !== "ALL" && u.userType !== userTypeFilter) return false;
            if (boardRoleFilter !== "ALL" && u.boardRole !== boardRoleFilter) return false;
            if (parkedFilter === "PARKED" && !u.parked) return false;
            if (parkedFilter === "ACTIVE" && u.parked) return false;
            if (parkedFilter === 'EXPIRED_LEASE' && !isExpiredSubtenant(u, todayIso)) return false;
            if (onlyUsersWithActiveBooking && !activeBookingUserIds.has(u.id)) return false;
            return true;
        });
    }, [
        users,
        userSearch,
        userTypeFilter,
        boardRoleFilter,
        parkedFilter,
        onlyUsersWithActiveBooking,
        activeBookingUserIds,
        todayIso
    ]);

    const openCreateUserModal = () => {
        setUserForm(emptyUserForm());
        setUserModalMode('create');
    }

    const openEditUserModal = (u: AdminUserItem) => {
        const matchedAptId =
            u.apartmentId != null
                ? String(u.apartmentId)
                : apartments.find((a) => a.apartmentNumber === u.apartmentNumber)?.id != null
                    ? String(apartments.find((a) => a.apartmentNumber === u.apartmentNumber)?.id)
                    : '';

        setUserForm({
            id: u.id,
            name: u.name ?? '',
            email: u.email ?? '',
            password: '',
            userType: String(u.userType ?? 'RESIDENT').toUpperCase(),
            boardRole: (u.boardRole ?? 'NONE') as BoardRole,
            apartmentId: matchedAptId,
            parked: Boolean(u.parked),
            leaseStartDate: u.leaseStartDate ? String(u.leaseStartDate).slice(0, 10) : '',
            leaseEndDate: u.leaseEndDate ? String(u.leaseEndDate).slice(0, 10) : '', 
        });
        setUserModalMode('edit');
    };

    const handleSaveUser = async (e: React.FormEvent) => {
        e.preventDefault();

        if (!authHeader) {
            pushToast('Missing authentication header. Please log in again.', "error");
            return;
        }

        setSavingUser(true);

        const isSubtenantForm = userForm.userType.toUpperCase() === 'SUBTENANT';
        const isEditing = userModalMode === 'edit' && userForm.id != null;
        const savedName = userForm.name.trim() || "User";

        const payload = {
            name: userForm.name.trim(),
            email: userForm.email.trim(),
            ...(userModalMode === 'create' && userForm.password.trim()
                ? { password: userForm.password }
                : {}),
            userType: userForm.userType,
            boardRole: userForm.boardRole,
            apartmentId: userForm.apartmentId ? Number(userForm.apartmentId) : null,
            parked: userForm.parked,
            leaseStartDate: isSubtenantForm && userForm.leaseStartDate ? userForm.leaseStartDate : null,
            leaseEndDate: isSubtenantForm && userForm.leaseEndDate ? userForm.leaseEndDate : null,
        };

        try {
            if (userModalMode === 'create') {
            const res = await fetch(`${API_BASE}/admin/users`, {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        Authorization: authHeader, 
                    },
                    credentials: 'include',
                    body: JSON.stringify(payload),
                });
                if (!res.ok) {
                    const raw = await res.text();
                    throw new Error(extractErrorMessage(raw, 'Could not create user.'));
                }
            } else if (isEditing) {
                const res = await fetch(`${API_BASE}/admin/users/${userForm.id}`, {
                    method: 'PUT',
                    headers: {
                        'Content-Type': 'application/json',
                        Authorization: authHeader,  
                    },
                    credentials: 'include',
                    body: JSON.stringify(payload),
                });
                if (!res.ok) {
                    const raw = await res.text();
                    throw new Error(extractErrorMessage(raw, 'Could not update user.'));
                }
            }

            await reloadAdminData();
            setUserModalMode(null);
            pushToast(
                isEditing ? `Updated user ${savedName}.` : `Created user ${savedName}.`, 
                "success"
            )
        } catch (err) {
            pushToast(
                err instanceof Error ? err.message : "Could not save user.", 
                "error"
            );
        } finally {
            setSavingUser(false);
        }
    };

    const handleConfirmDeleteUser = async () => {
        if (!authHeader) {
            pushToast('Missing authentication header. Please log in again.', "error");
            return;
        }
        
        if (!userToDelete) return;
        setDeletingUser(true);
        const deletedName = userToDelete.name;

        try {
            const res = await fetch(`${API_BASE}/admin/users/${userToDelete.id}`, {
                method: 'DELETE',
                headers: {
                        Authorization: authHeader, 
                    },
                credentials: 'include',
            });
            if (!res.ok) {
                    const raw = await res.text();
                    throw new Error(extractErrorMessage(raw, 'Could not delete user.'));
                }

            await reloadAdminData();
            setUserToDelete(null);
            pushToast(
                `Deleted user ${deletedName}.`, 
                "success"
            )
        } catch (err) {
            pushToast(
                err instanceof Error ? err.message : "Could not delete user.",
                "error"
            );
        } finally {
            setDeletingUser(false);
        }
    }
    
    const filteredApartments = useMemo(() => {
        return apartments.filter((apt) => {
            if (apartmentSearch.trim()) {
                const q = apartmentSearch.trim().toLowerCase();
                if (!apt.apartmentNumber.toLowerCase().includes(q)) return false;
            }
            const hasBooking = apt.hasActiveOrUpcomingBooking ?? activeBookingApartmentIds.has(apt.id);
            if (onlyApartmentsWithBooking && !hasBooking) return false;
            if (onlyApartmentsWithSubtenant && (apt.subtenantsCount ?? 0) === 0) return false;
            if (onlyApartmentsWithParked && (apt.parkedCount ?? 0) === 0) return false;
            return true;
        });
    }, [
        apartments,
        apartmentSearch,
        onlyApartmentsWithBooking,
        onlyApartmentsWithSubtenant,
        onlyApartmentsWithParked,
        activeBookingApartmentIds,
    ]);

    const toggleApartmentResidents = (apartmentId: number) => {
        setExpandedApartmentIds((prev) => {
            const next = new Set(prev);
            if (next.has(apartmentId)) {
                next.delete(apartmentId);
            } else {
                next.add(apartmentId);
            }
            return next;
        });
    };

    const filteredRooms = useMemo(() => {
        return rooms.filter((r) => {
            const isOpen = getRoomIsOpen(r);
            if (roomStatusFilter === "OPEN" && !isOpen) return false;
            if (roomStatusFilter === "CLOSED" && isOpen) return false;
            return true;
        });
    }, [rooms, roomStatusFilter]);

    const handleCancelBooking = async (bookingId: number) => {
        if(!authHeader) return;
        
        const response = await fetch(`${API_BASE}/bookings/${bookingId}`, {
            method: 'DELETE',
            headers: {
                Authorization: authHeader
            },
        });

        if (!response.ok) {
            const raw = await response.text();
            pushToast(extractErrorMessage(raw, "Could not remove the booking."), "error");
            return;
        }

        setBookings((prev) => { 
            const next = prev.filter((b) => b.id !== bookingId);
            setCachedHouseholdBookings(
                authHeader,
                next.filter((b) => Boolean(b.isBookedByMeOrHousehold))
            );
            return next;
        });

        setBookingToCancel(null);
        pushToast("Booking cancelled.", "success");
        window.dispatchEvent(new Event("laundry:schedule-updated"));
    };

    const handleBoardRoleChange = async (targetUser: AdminUserItem, nextRole: BoardRole) => {
        if (!authHeader) return;

        if (targetUser.boardRole === "SUPER_ADMIN" && !isSuperAdmin) {
            pushToast("Only Super Admin can change a Super Admin.", "error");
            return;
        }
        if ( targetUser.boardRole === "SUPER_ADMIN" && nextRole !== "SUPER_ADMIN" && superAdminCount <= 1) {
            pushToast("There must always be at least one Super Admin in the system.", "error");
            return;
        }

        const response = await fetch(`${API_BASE}/admin/users/${targetUser.id}/board-role`, {
            method: "PUT",
            headers: {
                "Content-Type": "application/json",
                Authorization: authHeader,
            },
            body: JSON.stringify({ boardRole: nextRole }),
        });

        if (!response.ok) {
            const raw = await response.text();
            pushToast(extractErrorMessage(raw, "Could not update board role."), "error");
            return;
        }
        
        setUsers((prev) => prev.map((u) => (u.id === targetUser.id ? { ...u, boardRole: nextRole } : u))
        );
        pushToast(`Role updated for ${targetUser.name} (${nextRole}).`, "success");
    };

    const handleToggleParked = async (targetUser: AdminUserItem) => {
        if (!authHeader) return;
        const nextParked = !targetUser.parked;
        
        const response = await fetch(`${API_BASE}/admin/users/${targetUser.id}/parked`, {
            method: "PUT",
            headers: {
                "Content-Type": "application/json",
                Authorization: authHeader,
            },
            body: JSON.stringify({ parked: nextParked }),
        });

        if (!response.ok) {
            const raw = await response.text();
            pushToast(extractErrorMessage(raw, "Could not update parked status."), "error");
            return;
        }

        const updatedUser: AdminUserItem = await response.json();

        setUsers((prev) => 
            prev.map((u) => (u.id === targetUser.id ? updatedUser: u))
        );
        pushToast(`${targetUser.name} is now ${updatedUser.parked ? 'parked' : 'active'}.`, "success");
    };

    const handleCreateApartment = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!authHeader || !newApartmentNumber.trim()) return;

        const response = await fetch(`${API_BASE}/admin/apartments`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                Authorization: authHeader,
            },
            body: JSON.stringify({ apartmentNumber: newApartmentNumber.trim() }),
        });

        if (!response.ok) {
            const raw = await response.text();
            pushToast(extractErrorMessage(raw, "Could not create apartment."), "error");
            return;
        }

        const created: AdminApartmentItem = await response.json();
        setApartments((prev) => [...prev, created]);
        setNewApartmentNumber("");
        pushToast(`Apartment ${created.apartmentNumber} created.`, "success");
    };

    const handleDeleteApartment = async (apt: AdminApartmentItem) => {
        if (!authHeader) return;

        const response = await fetch(`${API_BASE}/admin/apartments/${apt.id}`, {
            method: "DELETE",
            headers: {
                Authorization: authHeader,
            },
        });

        if (!response.ok) {
            const raw = await response.text();
            pushToast(extractErrorMessage(raw, "Could not remove apartment."), "error");
            return;
        }

        setApartments((prev) => prev.filter((a) => a.id !== apt.id));
        pushToast(`Apartment ${apt.apartmentNumber} removed.`, "success");
    };

    const handleToggleRoomStatus = async (room: AdminRoomItem) => {
        if (!authHeader) return;

        const currentlyOpen = getRoomIsOpen(room);
        const nextOpen = !currentlyOpen;
        const affected = activeBookingsByRoomId.get(room.id) ?? [];

        if (!nextOpen && affected.length > 0) {
            pushToast(`Observe: ${room.name} has ${affected.length} active/future booking(s) that will be affected.`, "watch");
        }

        const response = await fetch(`${API_BASE}/laundry-rooms/${room.id}/status?active=${encodeURIComponent(String(nextOpen))}`, {
            method: "PUT",
            headers: {
                Authorization: authHeader,
            },
        });

        if (!response.ok) {
            const raw = await response.text();
            pushToast(extractErrorMessage(raw, "Could not update room status."), "error");
            return;
        }

        setRooms((prev) => prev.map((r) => (r.id === room.id ? { ...r, isOpen: nextOpen, active: nextOpen }: r))
        );
        pushToast(`${room.name} is now ${nextOpen ? 'open' : 'locked'}.`, "success");
        window.dispatchEvent(new Event("laundry:schedule-updated"));
    };

    const handleCreateRoom = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!authHeader || !newRoomName.trim()) return;

        const response = await fetch(`${API_BASE}/laundry-rooms`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                Authorization: authHeader,
            },
            body: JSON.stringify({ 
                name: newRoomName.trim(),
                isEmergency: newRoomIsEmergency, 
            }),
        });

        if (!response.ok) {
            const raw = await response.text();
            pushToast(extractErrorMessage(raw, "Could not create room."), "error");
            return;
        }

        const created: AdminRoomItem = await response.json();
        setRooms((prev) => [...prev, created]);
        setNewRoomName("");
        setNewRoomIsEmergency(false);
        pushToast(`Room "${created.name}" created.`, "success");
    };

    const handleDeleteRoom = async (room: AdminRoomItem) => {
        if (!authHeader) return;

        const response = await fetch(`${API_BASE}/laundry-rooms/${room.id}`, {
            method: "DELETE",
            headers: {
                Authorization: authHeader,
            },
        });

        if (!response.ok) {
            const raw = await response.text();
            pushToast(extractErrorMessage(raw, "Could not remove room."), "error");
            return;
        }

        setRooms((prev) => prev.filter((r) => r.id !== room.id));
        pushToast(`Room "${room.name}" removed.`, "success");
    };

    if (!hasAdminAccess) {
        return (
            <div style={{ padding: '2rem', background: '#fff8f6', border: '1px solid #f6aea9', borderRadius: '8px', color: '#a50e0e' }}>
                <h2>Access denied</h2>
                <p>The admin panel is only available for board members (ADMIN / SUPER ADMIN)</p>
            </div>
        );
    }

    return (
        <div style={{
            background: '#f8fafc',
            padding: '2rem',
            borderRadius: '8px',
            border: '1px solid #e2e8f0',
            boxShadow: '0 1px 3px rgba(0,0,0,0.1)'
        }}>
            <div
                style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    flexWrap: 'wrap',
                    gap: '1rem',
                    marginBottom: '1.5rem',
                    paddingBottom: '1rem',
                    borderBottom: '1px solid #e2e8f0'
                }}
            >
                <div>
                    <h2 style={{ margin: 0, color: '#0f172a' }}>Admin Panel</h2>
                </div>

                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                    {(
                        [
                            ["bookings", "Bookings"],
                            ["users", "Users & Roles"],
                            ["apartments", "Apartments & Households"],
                            ["rooms", "Rooms & Status"],
                        ] as const
                    ).map(([tabKey, label]) => {
                        const isActiveTab = activeTab === tabKey;
                        return (
                            <button 
                                key={tabKey}
                                type="button"
                                className="ui-btn"
                                onClick={() => setActiveTab(tabKey)}
                                style={{
                                    padding: '0.5rem',
                                    borderRadius: '6px',
                                    border: isActiveTab ? '1px solid #1d4ed8' : '1px solid #cbd5e1',
                                    background: isActiveTab ? '#1d4ed8' : '#ffffff',
                                    color: isActiveTab ? '#ffffff' : '#1e293b',
                                    fontWeight: 600,
                                    cursor: 'pointer'
                                }}
                            >
                                {label}
                            </button>
                        );
                    })}
                </div>
            </div>

            {error && (
                <div
                    style={{
                        marginBottom: '1rem',
                        padding: '0.75rem 1rem',
                        borderRadius: '6px',
                        background: '#fef2f2',
                        border: '1px solid #fecaca',
                        color: '#991b1b'
                    }}
                >
                    {error}
                </div>
            )}

            {loading && <p style={{ color: '#475569'}}>Loading data...</p>}

            {activeTab === 'bookings' && (
                <div>
                    <div
                        style={{
                            display: 'flex',
                            gap: '0.5rem',
                            flexWrap: 'nowrap',
                            alignItems: 'center',
                            marginBottom: '1rem',
                            padding: '0.65rem 0.85rem',
                            background: '#ffffff',
                            borderRadius: '8px',
                            border: '1px solid #e2e8f0',
                            overflowX: 'auto'
                        }}
                    >
                        <button
                            type="button"
                            className="ui-btn"
                            onClick={() => setBookingScope('active')}
                            style={{
                                padding: '0.4rem 0.8rem',
                                borderRadius: '6px',
                                border: bookingScope === 'active' ? '1px solid #2563eb' : '1px solid #cbd5e1',
                                background: bookingScope === 'active' ? '#eff6ff' : '#ffffff',
                                color: bookingScope === 'active' ? '#1d4ed8' : '#334155',
                                fontWeight: 600,
                                cursor: 'pointer'
                            }}
                        >
                            Active & future
                        </button>
                        <button
                            type="button"
                            className="ui-btn"
                            onClick={() => setBookingScope('history')}
                            style={{
                                padding: '0.4rem 0.8rem',
                                borderRadius: '6px',
                                border: bookingScope === 'history' ? '1px solid #2563eb' : '1px solid #cbd5e1',
                                background: bookingScope === 'history' ? '#eff6ff' : '#ffffff',
                                color: bookingScope === 'history' ? '#1d4ed8' : '#334155',
                                fontWeight: 600,
                                cursor: 'pointer'
                            }}
                        >
                            History (7 days)
                        </button>

                        <input
                            type="date"
                            value={bookingDateFilter}
                            onChange={(e) => setBookingDayFilter(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        />
                        
                        <select
                            value={bookingRoomFilter}
                            onChange={(e) => setBookingRoomFilter(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        >
                            <option value="ALL">All rooms</option>
                            {rooms.map((r) => (
                                <option key={r.id} value={String(r.id)}>
                                    {r.name}
                                </option>
                            ))}
                        </select>

                        <input
                            type="text"
                            placeholder="Filter apartment..."
                            value={bookingApartmentFilter}
                            onChange={(e) => setBookingApartmentFilter(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        />

                        <span style={{ fontSize: '0.85rem', color: '#1e293b', background: '#f1f5f9', padding: '0.35rem 0.7rem', borderRadius: '999px', whiteSpace: 'normal', minWidth: 0 }}>
                            Number of bookings{bookingDateFilter ? ` (${bookingDateFilter}` : ''}:{' '}
                            <strong>{bookingsCountForSelectedData}</strong>
                        </span>
                    </div>

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
                        {displayedBookings.map((b) => (
                            <div
                                key={b.id}
                                style={{
                                    display: 'flex',
                                    justifyContent: 'space-between',
                                    alignItems: 'center',
                                    gap: '0.75rem',
                                    padding: '0.85rem 1rem',
                                    background: '#ffffff',
                                    border: '1px solid #e2e8f0',
                                    borderLeft: 
                                        bookingScope === 'active'
                                            ? '4px solid #2563eb'
                                            : '4px solid #64748b',
                                    borderRadius: '6px'
                                }}
                            >
                                <div>
                                    <div style={{ color: '#0f172a'}}>
                                        <strong>{b.laundryRoomName ?? `Room ${b.laundryRoomId}`}</strong>{' '}
                                        <span style={{ color: '#334155'}}>{b.bookingDate}</span> •{' '}
                                        <strong style={{ color: '#1d4ed8'}}>{b.timeSlot}</strong>
                                    </div>
                                    <div style={{ fontSize: '0.82rem', color: '#5f6368', marginTop: '0.2rem' }}>
                                        Apartment: <strong>{b.apartmentNumber ?? '---'}</strong> • User:{' '}
                                        {b.userName ?? 'Anonymized'}
                                    </div>
                                </div>

                                {bookingScope === 'active' && (
                                    <button
                                        type="button"
                                        className="ui-btn"
                                        onClick={() => setBookingToCancel(b)}
                                        style={{
                                            padding: '0.4rem 0.75rem',
                                            borderRadius: '6px',
                                            border: '1px solid #fca5a5',
                                            background: '#fef2f2',
                                            color: '#b91c1c',
                                            fontWeight: 600,
                                            cursor: 'pointer'
                                        }}
                                    >
                                        Remove
                                    </button>
                                )}
                            </div>
                        ))}
                    </div>
                </div>
            )}

            {activeTab === 'users' && (
                <div>
                    <div
                        style={{
                            display: 'flex',
                            gap: '0.75rem',
                            flexWrap: 'wrap',
                            alignItems: 'center',
                            marginBottom: '1rem',
                            padding: '0.75rem 1rem',
                            background: '#ffffff',
                            borderRadius: '8px',
                            border: '1px solid #e2e8f0'
                        }}
                    >
                        <input 
                            type="text"
                            placeholder="Search name, email, apartment..."
                            value={userSearch}
                            onChange={(e) => setUserSearch(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        />
                        <select
                            value={userTypeFilter}
                            onChange={(e) => setUserTypeFilter(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        >
                            <option value="ALL">All resident types</option>
                            <option value="RESIDENT">RESIDENT</option>
                            <option value="SUBTENANT">SUBTENANT</option>
                        </select>
                        <select
                            value={boardRoleFilter}
                            onChange={(e) => setBoardRoleFilter(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        >
                            <option value="ALL">All board roles</option>
                            <option value="NONE">NONE</option>
                            <option value="ADMIN">ADMIN</option>
                            <option value="SUPER_ADMIN">SUPER ADMIN</option>
                        </select>
                        <select
                            value={parkedFilter}
                            onChange={(e) => setParkedFilter(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        >
                            <option value="ALL">All account statuses</option>
                            <option value="ACTIVE">Not parked</option>
                            <option value="PARKED">Parked</option>
                            <option value="EXPIRED_LEASE">
                                Expired subtenant lease{expiredSubtenantCount > 0 ? ` (${expiredSubtenantCount})` : ''}
                            </option>
                        </select>
                        <label style={{ fontSize: '0.85rem', color: '#334155' }}>
                            <input 
                                type="checkbox"
                                checked={onlyUsersWithActiveBooking}
                                onChange={(e) => setOnlyUsersWithActiveBooking(e.target.checked)}
                            />{' '}
                            Has an active/future booking
                        </label>

                        <button
                            type="button"
                            className="ui-btn"
                            onClick={openCreateUserModal}
                            style={{
                                marginLeft: 'auto',
                                padding: '0.42rem 0.85rem',
                                borderRadius: '6px',
                                border: '1px solid #1d4ed8',
                                background: '#2563eb',
                                fontWeight: 600,
                                color: '#ffffff',
                                cursor: 'pointer'
                            }}
                        >
                            + Add user
                        </button>
                    </div>

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
                        {filteredUsers.map((u) => {
                            const isLastSuperAdmin = u.boardRole === "SUPER_ADMIN" && superAdminCount <= 1;
                            const canEditRole = u.boardRole === "SUPER_ADMIN" ? isSuperAdmin : true;
                            const hasBooking = activeBookingUserIds.has(u.id);

                            const todayIso = getLocalTodayIso();
                            const isSubtenant = String(u.userType ?? '').toUpperCase() === 'SUBTENANT';
                            const leaseStart = u.leaseStartDate ?? null;
                            const leaseEnd = u.leaseEndDate ?? null;
                            const isLeaseExpired = Boolean(isSubtenant && leaseEnd && leaseEnd < todayIso);

                            const accentBorderColor = isLeaseExpired
                                ? '#dc2626'
                                : u.parked    
                                    ? '#d97706'
                                    : u.boardRole === 'SUPER_ADMIN' || u.boardRole === 'ADMIN'
                                        ? '#7c3aed'
                                        : isSubtenant
                                            ? '#0d9488'
                                            : '#2563eb';

                            return (
                                <div
                                    key={u.id}
                                    style={{
                                        display: 'flex',
                                        justifyContent: 'space-between',
                                        alignItems: 'center',
                                        flexWrap: 'wrap',
                                        gap: '0.75rem',
                                        padding: "0.85rem 1rem",
                                        background: '#ffffff',
                                        border: '1px solid #e2e8f0',
                                        borderLeft: `4px solid ${accentBorderColor}`,
                                        borderRadius: '6px'
                                    }}
                                >
                                    <div>
                                        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                                            <strong style={{ color: '#0f172a'}}>{u.name}</strong> 
                                            <span style={{ fontSize: '0.85rem', color: '#475569'}}>
                                                ({u.email})
                                            </span>
                                            <span style={{
                                                fontSize: '0.75rem',
                                                fontWeight: 600,
                                                padding: '0.15rem 0.5rem',
                                                borderRadius: '999px',
                                                background: u.parked ? '#fef3c7' : '#dcfce7',
                                                color: u.parked ? '#92400e' : '#166534'
                                            }}>
                                                {u.parked ? 'Parked' : 'Active'}
                                            </span>
                                            {hasBooking && (
                                                <span
                                                    style={{
                                                        fontSize: '0.75rem',
                                                        fontWeight: 600,
                                                        padding: '0.15rem 0.5rem',
                                                        borderRadius: '999px',
                                                        background: '#dbeafe',
                                                        color: '#1e40af'
                                                    }}
                                                >
                                                    Active booking
                                                </span>
                                            )}
                                        </div>
                                        <div style={{ fontSize: '0.82rem', color: '#475569', marginTop: '0.25rem' }}>
                                                Apt: <strong>{u.apartmentNumber ?? 'None'}</strong> • Type:{' '}
                                                {u.userType} • Role: <strong>{u.boardRole}</strong>
                                        </div>

                                        {isSubtenant && (
                                            <div
                                                style={{
                                                    display: 'flex',
                                                    alignItems: 'center',
                                                    gap: '0.5rem',
                                                    flexWrap: 'wrap',
                                                    fontSize: '0.8rem',
                                                    marginTop: '0.3rem',
                                                    color: isLeaseExpired ? '#991b1b' : '#334155'
                                                }}
                                            >
                                                <span>
                                                    Contract: <strong>{leaseStart ?? '-'}</strong> to{' '}
                                                    <strong>{leaseEnd ?? '-'}</strong>
                                                </span>
                                                {isLeaseExpired && (
                                                    <span
                                                        style={{
                                                            fontSize: '0.72rem',
                                                            fontWeight: 700,
                                                            padding: '0.12rem 0.5rem',
                                                            borderRadius: '999px',
                                                            background: '#fee2e2',
                                                            color: '#991b1b'
                                                        }}
                                                    >
                                                        Lease expired • Account unavailable
                                                    </span>
                                                )}
                                            </div>
                                        )}
                                    </div>

                                    <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center' }}>
                                        <select
                                            value={u.boardRole ?? 'NONE'}
                                            disabled={!canEditRole}
                                            onChange={(e) => 
                                                void handleBoardRoleChange(
                                                    u,
                                                    e.target.value as BoardRole
                                                )
                                            }
                                            style={{
                                                padding: '0.42rem 0.6rem',
                                                borderRadius: '6px',
                                                border: '1px solid #cbd5e1',
                                                background: '#ffffff'
                                            }}
                                        >
                                            <option value="NONE">NONE</option>
                                            <option value="ADMIN">ADMIN</option>
                                            {isSuperAdmin && (
                                                <option value="SUPER_ADMIN">SUPER ADMIN</option>
                                            )}
                                        </select>

                                        {isLastSuperAdmin && (
                                            <span style={{ fontSize: '0.78rem', color: '#92400e', fontWeight: 500 }}>
                                                At least 1 Super Admin is required
                                            </span>
                                        )}

                                        <button
                                            type="button"
                                            className="ui-btn"
                                            onClick={() => void handleToggleParked(u)}
                                            style={{
                                                padding: '0.35rem 0.7rem',
                                                borderRadius: '6px',
                                                border: u.parked ? '1px solid #86efac' : '1px solid #fcd34d',
                                                background: u.parked ? '#f0fdf4' : '#fffbeb',
                                                color: u.parked ? '#166534' : '#92400e',
                                                cursor: 'pointer'
                                            }}
                                        >
                                            {u.parked ? 'Unpark' : 'Park'}
                                        </button>

                                        <button
                                            type="button"
                                            className="ui-btn"
                                            onClick={() => openEditUserModal(u)}
                                            style={{
                                                padding: '0.38rem 0.7rem',
                                                borderRadius: '6px',
                                                border: '1px solid #cbd5e1',
                                                background: '#ffffff',
                                                color: '#0f172a',
                                                fontWeight: 600,
                                                cursor: 'pointer'
                                            }}
                                        >
                                            Edit
                                        </button>
                                        <button
                                            type="button"
                                            className="ui-btn"
                                            disabled={isLastSuperAdmin}
                                            title={isLastSuperAdmin ? 'At least 1 Super Admin is required' : 'Delete user'}
                                            onClick={() => setUserToDelete(u)}
                                            style={{
                                                padding: '0.38rem 0.7rem',
                                                borderRadius: '6px',
                                                border: isLastSuperAdmin ? '1px solid #e2e8f0' : '1px solid #fca5a5',
                                                background: isLastSuperAdmin ? '#f8fafc' : '#fef2f2',
                                                color: isLastSuperAdmin ? '#94a3b8' : '#b91c1c',
                                                fontWeight: 600,
                                                cursor: isLastSuperAdmin ? 'not-allowed' : 'pointer'
                                            }}
                                        >
                                            Delete
                                        </button>
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}

            {activeTab === 'apartments' && (
                <div>
                    <form
                        onSubmit={(e) => void handleCreateApartment(e)}
                        style={{ 
                            display: 'flex', 
                            gap: '0.5rem', 
                            marginBottom: '1rem',
                            padding: '0.75rem 1rem',
                            background: '#ffffff',
                            borderRadius: '8px',
                            border: '1px solid #e2e8f0' 
                        }}
                    >
                        <input 
                            type="text"
                            placeholder="New apartment number (e.g. 1202)"
                            value={newApartmentNumber}
                            onChange={(e) => setNewApartmentNumber(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        />
                        <button 
                            type="submit"
                            className="ui-btn"
                            style={{
                                padding: '0.45rem 0.9rem',
                                borderRadius: '6px',
                                border: '1px solid #1d4ed8',
                                background: '#2563eb',
                                color: '#ffffff',
                                fontWeight: 600,
                                cursor: 'pointer'
                            }}
                        >
                            Create apartment
                        </button>
                    </form>

                    <div
                        style={{
                            display: 'flex',
                            gap: '0.75rem',
                            flexWrap: 'wrap',
                            alignItems: 'center',
                            marginBottom: '1rem',
                            padding: '0.75rem 1rem',
                            background: '#ffffff',
                            borderRadius: '8px',
                            border: '1px solid #e2e8f0'
                        }}
                    >
                        <input 
                            type="text"
                            placeholder="Search apartment number..."
                            value={apartmentSearch}
                            onChange={(e) => setApartmentSearch(e.target.value)}
                            style={{
                                padding: '0.42rem 0.6rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        />
                        <label style={{ fontSize: '0.85rem', color: '#334155' }}>
                            <input
                                type="checkbox"
                                checked={onlyApartmentsWithBooking}
                                onChange={(e) => setOnlyApartmentsWithBooking(e.target.checked)}
                            />{' '}
                            Active/future booking
                        </label>
                        <label style={{ fontSize: '0.85rem', color: '#334155' }}>
                            <input
                                type="checkbox"
                                checked={onlyApartmentsWithSubtenant}
                                onChange={(e) => setOnlyApartmentsWithSubtenant(e.target.checked)}
                            />{' '}
                            Has subtenant
                        </label>
                        <label style={{ fontSize: '0.85rem', color: '#334155' }}>
                            <input
                                type="checkbox"
                                checked={onlyApartmentsWithParked}
                                onChange={(e) => setOnlyApartmentsWithParked(e.target.checked)}
                            />{' '}
                            Has parked resident
                        </label>
                    </div>

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
                        {filteredApartments.map((apt) => {
                            const totalResidents = apt.residentsCount ?? 0;
                            const hasBooking = 
                                activeBookingApartmentIds.has(apt.id) ||
                                Boolean(apt.hasActiveOrUpcomingBooking);
                            const isExpanded = expandedApartmentIds.has(apt.id);

                            const aptResidents =
                                users.filter(
                                    (u) =>
                                        u.apartmentId === apt.id ||
                                        (u.apartmentNumber != null &&
                                            String(u.apartmentNumber) === String(apt.apartmentNumber))
                                );

                            return (
                                <div
                                    key={apt.id}
                                    style={{
                                        padding: '0.85rem 1rem',
                                        background: '#ffffff',
                                        border: '1px solid #e2e8f0',
                                        borderRadius: '6px'
                                    }}
                                >
                                    <div
                                        style={{
                                            display: 'flex',
                                            justifyContent: 'space-between',
                                            alignItems: 'center',
                                            flexWrap: 'wrap',
                                            gap: '0.75rem'
                                        }}
                                    >
                                        <div>
                                            <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                                                <strong style={{ color: '#0f172a'}}>
                                                    Apartment {apt.apartmentNumber}
                                                </strong>
                                                <span
                                                    style={{
                                                        fontSize: '0.75rem',
                                                        fontWeight: 600,
                                                        padding: '0.15rem 0.55rem',
                                                        borderRadius: '999px',
                                                        background: hasBooking ? '#dbeafe' : '#f1f5f9',
                                                        color: hasBooking ? '#1e40af' : '#475569'
                                                    }}
                                                >
                                                    {hasBooking ? 'Has active/future booking' : 'No active bookings'}
                                                </span>
                                            </div>
                                            <div style={{ fontSize: '0.82rem', color: '#475569', marginTop: '0.25rem' }}>
                                                Household/residents: {totalResidents} (Subtenant:{' '}
                                                <strong>{apt.subtenantsCount ?? 0}</strong>, Parked: {' '}
                                                <strong>{apt.parkedCount ?? 0}</strong>)
                                            </div>
                                        </div>

                                        <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center' }}>
                                            <button
                                                type="button"
                                                className="ui-btn"
                                                onClick={() => toggleApartmentResidents(apt.id)}
                                                style={{
                                                    padding: '0.38rem 0.75rem',
                                                    borderRadius: '6px',
                                                    border: '1px solid #bfdbfe',
                                                    background: isExpanded ? '#eff6ff' : '#ffffff',
                                                    color: '#1d4ed8',
                                                    fontWeight: 600,
                                                    cursor: 'pointer'
                                                }}
                                            >
                                                {isExpanded ? 'Hide residents' : 'Show residents'}
                                            </button>
                                            <button
                                                type="button"
                                                className="ui-btn"
                                                disabled={totalResidents > 0}
                                                title={
                                                    totalResidents > 0
                                                        ? "Cannot be removed while apartment has residents"
                                                        : "Remove apartment"
                                                }
                                                onClick={() => void handleDeleteApartment(apt)}
                                                style={{
                                                    padding: '0.38rem 0.75rem',
                                                    borderRadius: '6px',
                                                    border: totalResidents > 0 ? '1px solid #e2e8f0' : '1px solid #fca5a5',
                                                    background: totalResidents > 0 ? '#f8fafc' : '#fef2f2',
                                                    color: totalResidents > 0 ? '#94a3b8' : '#b91c1c',
                                                    fontWeight: 600,
                                                    cursor: totalResidents > 0 ? 'not-allowed' : 'pointer'
                                                }}
                                            >
                                                Delete
                                            </button>
                                        </div>
                                    </div>

                                    {isExpanded && (
                                        <div
                                            style={{
                                                marginTop: '0.75rem',
                                                paddingTop: '0.75rem',
                                                borderTop: '1px dashed #cbd5e1',
                                                display: 'flex',
                                                flexDirection: 'column',
                                                gap: '0.4rem'
                                            }}
                                        >
                                            {aptResidents.length === 0 ? (
                                                <span style={{ fontSize: '0.82rem', color: '#64748b' }}>
                                                    No residents listed for this apartment.
                                                </span>
                                            ) : (
                                                aptResidents.map((res, idx) => (
                                                    <div
                                                        key={res.id ?? `${apt.id}-${idx}`}
                                                        style={{
                                                            display: 'flex',
                                                            justifyContent: 'space-between',
                                                            alignItems: 'center',
                                                            flexWrap: 'wrap',
                                                            gap: '0.5rem',
                                                            padding: '0.45rem 0.7rem',
                                                            background: '#f8fafc',
                                                            borderRadius: '6px',
                                                            fontSize: '0.82rem',
                                                            color: '#1e293b'
                                                        }}
                                                    >
                                                        <div>
                                                            <strong>{res.name}</strong>
                                                            {res.email ? ` • ${res.email}` : ''}
                                                        </div>
                                                        <div style={{ display: 'flex', gap: '0.4rem', alignItems: 'center' }}>
                                                            {res.userType && (
                                                                <span
                                                                    style={{
                                                                        padding: '0.1rem 0.45rem',
                                                                        borderRadius: '999px',
                                                                        background: '#e0e7ff',
                                                                        color: '#3730a3',
                                                                        fontWeight: 600
                                                                    }}
                                                                >
                                                                    {res.userType}
                                                                </span>
                                                            )}
                                                            {res.parked && (
                                                                <span
                                                                    style={{
                                                                        padding: '0.1rem 0.45rem',
                                                                        borderRadius: '999px',
                                                                        background: '#fef3c7',
                                                                        color: '#92400e',
                                                                        fontWeight: 600
                                                                    }}
                                                                >
                                                                    Parked
                                                                </span>
                                                            )}
                                                        </div>
                                                    </div>
                                                ))
                                            )}
                                        </div>
                                    )}
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}

            {activeTab === 'rooms' && (
                <div>
                    <form
                        onSubmit={(e) => void handleCreateRoom(e)}
                        style={{
                            display: 'flex',
                            gap: '0.5rem',
                            flexWrap: 'wrap',
                            alignItems: 'center',
                            marginBottom: '1rem',
                            padding: '0.75rem 1rem',
                            background: '#ffffff',
                            borderRadius: '8px',
                            border: '1px solid #e2e8f0'
                        }}
                    >
                        <input 
                            type="text"
                            placeholder="New room name..."
                            value={newRoomName}
                            onChange={(e) => setNewRoomName(e.target.value)}
                            style={{
                                padding: '0.45rem 0.7rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        />
                        <label style={{ fontSize: '0.85rem', color: '#334155' }}>
                            <input
                                type="checkbox"
                                checked={newRoomIsEmergency}
                                onChange={(e) => setNewRoomIsEmergency(e.target.checked)}
                            />{' '}
                            Emergency (1h)
                        </label>
                        <button 
                            type="submit"
                            className="ui-btn"
                            style={{
                                padding: '0.45rem 0.9rem',
                                borderRadius: '6px',
                                border: '1px solid #1d4ed8',
                                background: '#2563eb',
                                color: '#ffffff',
                                fontWeight: 600,
                                cursor: 'pointer'
                            }}
                        >
                            Create room
                            </button>
                    </form>

                    <div style={{ marginBottom: '1rem' }}>
                        <select
                            value={roomStatusFilter}
                            onChange={(e) => setRoomStatusFilter(e.target.value)}
                            style={{
                                padding: '0.45rem 0.7rem',
                                borderRadius: '6px',
                                border: '1px solid #cbd5e1',
                                background: '#ffffff'
                            }}
                        >
                            <option value="ALL">All rooms</option>
                            <option value="OPEN">Open rooms</option>
                            <option value="CLOSED">Locked rooms</option>
                        </select>
                    </div>

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
                        {filteredRooms.map((room) => {
                            const isOpen = getRoomIsOpen(room);
                            const affectedCount = (activeBookingsByRoomId.get(room.id) ?? []).length;

                            return (
                                <div
                                    key={room.id}
                                    style={{
                                        display: 'flex',
                                        justifyContent: 'space-between',
                                        alignItems: 'center',
                                        flexWrap: 'wrap',
                                        gap: '0.75rem',
                                        padding: '0.85rem 1rem',
                                        background: isOpen ? '#ffffff' : '#fff5f5',
                                        border: isOpen ? '1px solid #e2e8f0' : '1px solid #fecaca',
                                        borderRadius: '6px'
                                    }}
                                >
                                    <div>
                                        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                                            <strong style={{ color: '#0f172a'}}>{room.name}</strong>
                                            <span
                                                style={{
                                                    fontSize: '0.75rem',
                                                    fontWeight: 600,
                                                    padding: '0.15rem 0.55rem',
                                                    borderRadius: '999px',
                                                    background: isOpen ? '#dcfce7' : '#fee2e2',
                                                    color: isOpen ? '#166534' : '#991b1b'
                                                }}
                                            >
                                                {isOpen ? 'Open' : 'Locked'}
                                            </span>
                                        </div>
                                        <div style={{ fontSize: '0.82rem', color: '#475569', marginTop: '0.25rem' }}>
                                            Active/future bookings: <strong>{affectedCount}</strong>
                                        </div>
                                    </div>

                                    <div style={{ display: 'flex', gap: '0.5rem' }}>
                                        <button
                                            type="button"
                                            className="ui-btn"
                                            onClick={() => void handleToggleRoomStatus(room)}
                                            style={{
                                                padding: '0.45rem 0.9rem',
                                                borderRadius: '6px',
                                                border: isOpen ? '1px solid #fcd34d' : '1px solid #86efac',
                                                background: isOpen ? '#fffbeb' : '#f0fdf4',
                                                color: isOpen ? '#92400e' : '#166534',
                                                fontWeight: 600,
                                                cursor: 'pointer'
                                            }}
                                        >
                                            {isOpen ? 'Lock room' : 'Open room'}
                                        </button>
                                        <button
                                            type="button"
                                            className="ui-btn"
                                            disabled={affectedCount > 0}
                                            title={
                                                affectedCount > 0
                                                    ? "Cannot be removed while room has active bookings"
                                                    : "Delete room"
                                            }
                                            onClick={() => void handleDeleteRoom(room)}
                                            style={{
                                                padding: '0.45rem 0.9rem',
                                                borderRadius: '6px',
                                                border: affectedCount > 0 ? '1px solid #e2e8f0' : '1px solid #fca5a5',
                                                background: affectedCount > 0 ? '#f8fafc' : '#fef2f2',
                                                color: affectedCount > 0 ? '#94a3b8' : '#b91c1c',
                                                fontWeight: 600,
                                                cursor: affectedCount > 0 ? 'not-allowed' : 'pointer'
                                            }}
                                        >
                                            Delete
                                        </button>
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}

            {bookingToCancel && (
                <ConfirmCancelModal 
                    booking={bookingToCancel}
                    onClose={() => setBookingToCancel(null)}
                    onConfirm={handleCancelBooking}
                />
            )}

            <UserFormModal 
                mode={userModalMode}
                form={userForm}
                apartments={apartments}
                isSuperAdmin={isSuperAdmin}
                saving={savingUser}
                onChange={setUserForm}
                onClose={() => setUserModalMode(null)}
                onSubmit={(e) => void handleSaveUser(e)}
            />
            <ConfirmDeleteUserModal 
                user={userToDelete}
                deleting={deletingUser}
                onClose={() => setUserToDelete(null)}
                onConfirm={() => void handleConfirmDeleteUser()}
            />

            <ToastContainer 
                toasts={toasts}
                onClose={(id) => setToasts((prev) => prev.filter((t) => t.id !== id))}
                placement="bottom-left"
            />
        </div>
    );
}