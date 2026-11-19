import { useState, useEffect, useMemo } from "react";
import type { BookingResponse } from "../types/bookings";
import BookingModal from "../components/BookingModal";
import ConfirmCancelModal from "../components/ConfirmCancelModal";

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
            name: nextDay.toLocaleDateString('sv-SE', { weekday: 'long' }),
            dateString: `${year}-${month}-${date}`,
            displayDate: nextDay.toLocaleDateString('sv-SE', { month: 'short', day: 'numeric' }),
            fullDate: new Date(nextDay)
        });
    }
    return weekDays;
}

const TIME_SLOTS = [
    "07:00-08:00", "08:00-09:00", "09:00-10:00", "10:00-11:00",
    "11:00-12:00", "12:00-13:00", "13:00-14:00", "14:00-15:00",
    "15:00-16:00", "16:00-17:00", "17:00-18:00", "18:00-19:00", 
    "19:00-20:00", "20:00-21:00", "21:00-22:00", "22:00-23:00"     
];

const TEST_USERS = [
    { name: "Anna Andersson (resident)", email: "anna@example.com" },
    { name: "Erik Eriksson (admin)", email: "erik@example.com" },
    { name: "Johan Subtenanter (subtenant)", email: "johan@example.com" },
    { name: "Lisa Larsson (superadmin)", email: "lisa@example.com" },
    { name: "Frida Fredriksson (resident)", email: "frida@example.com" },
    { name: "Adam Adamsson (parked resident)", email: "adam@example.com" },
];

function parseSlot(slotStr: string) {
    const [start, end] = slotStr.split("-");
    return {
        startHour: parseInt(start.split(":")[0], 10),
        endHour: parseInt(end.split(":")[0], 10)
    };
}

export default function BookingPage() {
    const [currentDate, setCurrentDate] = useState<Date>(new Date());
    const [bookings, setBookings] = useState<BookingResponse[]>([]);
    const [selectedUserEmail, setSelectedUserEmail] = useState<string>(TEST_USERS[0].email);

    const [activeBookingModal, setActiveBookingModal] = useState<{ date: string; startSlot: string } | null>(null);
    const [bookingToCancel, setBookingToCancel] = useState<BookingResponse | null>(null);

    const laundryRoomId = 1;

    const weekDays = useMemo(() => {
        return getWeekDays(currentDate);
    }, [currentDate]);

    useEffect(() => {
        const startDate = weekDays[0].dateString;
        const endDate = weekDays[6].dateString;
        const credentials = btoa(`${selectedUserEmail}:password123`);
        
        async function fetchWeekBookings() {
            try {
                const response = await fetch(
                    `http://localhost:8080/api/bookings?laundryRoomId=${laundryRoomId}&start=${startDate}&end=${endDate}`,
                    {
                        headers: {
                            'Authorization': `Basic ${credentials}`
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
        fetchWeekBookings();
    }, [currentDate, weekDays, selectedUserEmail]);

    const getBookingForCell = (dateString: string, slot: string) => {
        const cell = parseSlot(slot);
        return bookings.find(b => {
            if (b.bookingDate !== dateString) return false;
            const bSlot = parseSlot(b.timeSlot);
            return cell.startHour >= bSlot.startHour && cell.startHour < bSlot.endHour;
        });
    }

    //const validateAndOpenModal = (dateString: string, slot: string) => {
    //    const startInfo = parseSlot(slot);
    //    const now = new Date();
    //    const slotDate = new Date(dateString);
    //    slotDate.setHours(startInfo.startHour, 0, 0, 0);
//
    //    if (slotDate < now) {
    //        alert("You can't make a booking that's in the past.");
    //        return;
    //    }
//
    //    setActiveBookingModal({ date: dateString, startSlot: slot })
    //}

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
        const startHour = parseInt(slotString.split("-")[0].split(":")[0], 10);

        const slotDate = new Date(year, month - 1, day, startHour, 0, 0, 0);
        return slotDate < now;
    };

    const handleConfirmBooking = async (selectedDuration: number) => {
        if (!activeBookingModal) return;

        const startInfo = parseSlot(activeBookingModal.startSlot);
        const endHour = startInfo.startHour + selectedDuration;

        if (endHour > 23) {
            alert("Bookings cannot extend past 23:00.");
            return;
        }

        const formattedTimeSlot = `${String(startInfo.startHour).padStart(2, '0')}:00-${String(endHour).padStart(2, '0')}:00`;

        for (let h = startInfo.startHour; h < endHour; h++) {
            const checkSlot = `${String(h).padStart(2, '0')}:00-${String(h+1).padStart(2, '0')}:00`;
            const existing = getBookingForCell(activeBookingModal.date, checkSlot);
            if (existing) {
                alert(`Chosen time slot conflicts with an existing booking (${existing.timeSlot})!`);
                return;
            }
        }

        const payload = {
            bookingDate: activeBookingModal.date,
            timeSlot: formattedTimeSlot,
            apartmentId: 1,
            laundryRoomId: laundryRoomId
        };

        const credentials = btoa(`${selectedUserEmail}:password123`);

        try {
            const response = await fetch('http://localhost:8080/api/bookings', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Basic ${credentials}`
                },
                body: JSON.stringify(payload),
            });

            if (!response.ok) {
                const errorText = await response.text();
                alert(`Could not book: ${errorText}`);
                return;
            }

            const created: BookingResponse = await response.json();
            setBookings(prev => [...prev, created]);
            setActiveBookingModal(null);
            alert("Booking was made!");

        } catch (error) {
            console.error("Error when booking:", error);
        }
    };
    
    const handleConfirmCancel = async (bookingId: number) => {
        const credentials = btoa(`${selectedUserEmail}:password123`);

        try {
            const response = await fetch(`http://localhost:8080/api/bookings/${bookingId}`, {
                method: 'DELETE',
                headers: {
                    'Authorization': `Basic ${credentials}`
                }
            });

            if (!response.ok) {
                const errorText = await response.text();
                alert(`Could not cancel booking: ${errorText}`);
                return;
            }

            setBookings(prev => prev.filter(b => b.id !== bookingId));
            setBookingToCancel(null);
        } catch (error) {
            console.error("Error when cancelling booking:", error);
        }
    };
    
    return (
        <div style={{ background: 'white', padding: '2rem', borderRadius: '8px', boxShadow: '0 1px 3px rgba(0,0,0,0.1)' }}>
            
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem' }}>
                <h2>Laundry Room 1 - Weekly Schedule</h2>

                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', background: '#f8f9fa', padding: '0.5rem 1rem', borderRadius: '6px', border: '1px solid #e0e0e0' }}>
                    <span style={{ fontSize: '0.85rem', fontWeight: 500 }}>Logged in as:</span>
                    <select
                        value={selectedUserEmail}
                        onChange={(e) => setSelectedUserEmail(e.target.value)}
                        style={{ padding: '0.3rem', borderRadius: '4px', border: '1px solid #ccc'}}
                    >
                        {TEST_USERS.map(u => (
                            <option key={u.email} value={u.email}>{u.name}</option>
                        ))}
                    </select>
                </div>
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem' }}>
                <button 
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
                    onClick={handleNextWeek}
                    style={{ padding: '0.5rem 1rem', cursor: 'pointer' }}
                >
                    Next week →
                </button>
            </div>

            <div style={{
                display: 'grid',
                gridTemplateColumns: '90px repeat(7, 1fr)',
                gridTemplateRows: `auto repeat(${TIME_SLOTS.length}, minmax(45px, auto))`,
                gap: '1px',
                backgroundColor: '#e0e0e0',
                border: '1px solid #e0e0e0',
                borderRadius: '6px',
                overflow: 'hidden'
            }}>
                <div style={{ gridColumn: 1, gridRow: 1, background: '#f8f9fa', padding: '10px', fontWeight: 'bold', textAlign: 'center', fontSize: '0.85rem' }}>
                    Time
                </div>
                {weekDays.map((day, dayIndex) => (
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

                {weekDays.map((day, dayIndex) => 
                    TIME_SLOTS.map((slot, slotIndex) => {
                        const booking = getBookingForCell(day.dateString, slot);
                        //const isBooked = !!booking;
                        //const hasPassed = isTimePassed(day.dateString, slot);
                        //const isStartRow = booking && parseSlot(booking.timeSlot).startHour === parseSlot(slot).startHour;
                        const cell = parseSlot(slot);

                        if (booking) {
                            const bSlot = parseSlot(booking.timeSlot);
                            if (cell.startHour !== bSlot.startHour) {
                                return null;
                            }

                            const spanRows = bSlot.endHour - bSlot.startHour;

                            //let bgColor = 'white';
                            //if (isBooked) bgColor = '#fce8e6'
                            //else if (hasPassed) bgColor = '#f1f3f4';

                            return (
                                <div 
                                    key={`${day.dateString}-${slot}`} 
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
                                        gap: '3px'
                                    }}
                                >
                                    <span style={{ color: '#c5221f', fontWeight: 'bold' }}>
                                        {booking.userName}
                                    </span>
                                    <span style={{ color: '#5f6368', fontSize: '0.65rem' }}>
                                        {booking.timeSlot}
                                    </span>
                                    {booking.isBookedByMeOrHousehold && (
                                        <button
                                            onClick={() => setBookingToCancel(booking)}
                                            style={{ 
                                                marginTop: '4px',
                                                padding: '3px 8px',
                                                fontSize: '0.65rem',
                                                background: 'white',
                                                color: '#c5221f',
                                                border: '1px solid #c5521f',
                                                borderRadius: '3px',
                                                cursor: 'pointer'
                                            }}
                                        >
                                            Cancel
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
                                onClick={() => setActiveBookingModal({ date: day.dateString, startSlot: slot })}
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
                    date={activeBookingModal.date}
                    startSlot={activeBookingModal.startSlot}
                    onClose={() => setActiveBookingModal(null)}
                    onConfirm={handleConfirmBooking}
                />
            )}

            {bookingToCancel && (
                <ConfirmCancelModal 
                    booking={bookingToCancel}
                    onClose={() => setBookingToCancel(null)}
                    onConfirm={handleConfirmCancel}
                />
            )}
        </div>
    );
}