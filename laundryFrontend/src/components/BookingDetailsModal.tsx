import type { BookingResponse } from "../types/bookings";

interface BookingDetailsModalProps {
    booking: BookingResponse;
    isBoardAdmin: boolean;
    onClose: () => void;
    onMoveClick: (booking: BookingResponse) => void;
    onCancelClick: (booking: BookingResponse) => void;
}

export default function BookingDetailsModal({
    booking,
    isBoardAdmin,
    onClose,
    onMoveClick,
    onCancelClick,
}: BookingDetailsModalProps) {
    const canManageBooking = Boolean(booking.isBookedByMeOrHousehold) || isBoardAdmin;

    return (
        <div 
            onClick={onClose}    
            style={{
                position: 'fixed', 
                top: 0, 
                left: 0, 
                right: 0, 
                bottom: 0,
                background: 'rgba(0,0,0,0.5)', 
                display: 'flex', 
                alignItems: 'center', 
                justifyContent: 'center', 
                zIndex: 1000
            }}
        >
            <div
                onClick={(e) => e.stopPropagation()}
                style={{ 
                    position: 'relative',
                    background: 'white', 
                    padding: '1.5rem 1.75rem', 
                    borderRadius: '8px', 
                    width: '320px', 
                    boxShadow: '0 4px 12px rgba(0,0,0,0.15)' 
                }}
            >
                <button
                    type="button"
                    aria-label="Close modal"
                    onClick={onClose}
                    style={{
                        position: 'absolute',
                        top: '1rem',
                        right: '1rem',
                        width: '28px',
                        height: '28px',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        background: 'transparent',
                        color: '5f6368',
                        border: 'none',
                        borderRadius: '4px',
                        fontSize: '1.2rem',
                        lineHeight: 1,
                        cursor: 'pointer'
                    }}
                >
                    ×
                </button>
                
                <h3 style={{ marginTop: 0, marginBottom: '0.75rem' }}>Booking details</h3>

                <div style={{ fontSize: '0.9rem', color: '#5f6368', marginBottom: '1.5rem', lineHeight: 1.6 }}>
                    <div><strong>Booked by:</strong> {booking.userName} <br/></div>
                    <div><strong>Date:</strong> {booking.bookingDate} <br/></div>
                    <div><strong>Time slot:</strong> {booking.timeSlot}</div>
                    {booking.isBookedByMeOrHousehold && (
                        <div style={{ marginTop: '0.45rem', color: '#13733', fontSize: '0.8rem', fontWeight: 500 }}>
                            Booking belongs to you / your household
                        </div>
                    )}
                    {!booking.isBookedByMeOrHousehold && isBoardAdmin && (
                        <div style={{ marginTop: '0.45rem', color: '#1967d2', fontSize: "0.8rem", fontWeight: 500 }}>
                            Managing as admin
                        </div>
                    )}
                </div>

                <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
                    {canManageBooking && (
                        <div style={{ display: 'flex', gap: '0.5rem'}}>
                            <button
                                type="button"
                                className="ui-btn"
                                onClick={() => onMoveClick(booking)}
                                style={{ 
                                    flex: 1,
                                    padding: '0.55rem 0.85rem', 
                                    background: '#1967d2', 
                                    color: 'white',
                                    border: 'none', 
                                    borderRadius: '4px', 
                                    cursor: 'pointer',
                                    fontWeight: 500,
                                    whiteSpace: 'nowrap'
                                }}
                            >
                                Update booking
                            </button>

                            <button
                                type="button"
                                className="ui-btn"
                                onClick={() => onCancelClick(booking)}
                                style={{ 
                                    flex: 1,
                                    padding: '0.55rem 0.85rem', 
                                    background: '#c5221f', 
                                    color: 'white',
                                    border: 'none', 
                                    borderRadius: '4px', 
                                    cursor: 'pointer',
                                    fontWeight: 500,
                                    whiteSpace: 'nowrap'
                                }}
                            >
                                Cancel booking
                            </button>
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}