import type { BookingResponse } from "../types/bookings";

interface ConfirmCancelModalProps {
    booking: BookingResponse;
    onClose: () => void;
    onConfirm: (bookingId: number) => void;
}

export default function ConfirmCancelModal({ booking, onClose, onConfirm }: ConfirmCancelModalProps) {
    return (
        <div style={{
            position: 'fixed', top: 0, left: 0, right: 0, bottom: 0,
            background: 'rgba(0,0,0,0.5)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 1000
        }}>
            <div style={{ background: 'white', padding: '2rem', borderRadius: '8px', width: '320px', boxShadow: '0 4px 12px rgba(0,0,0,0.15' }}>
                <h3 style={{ marginTop: 0 }}>Cancel booking?</h3>
                <p style={{ fontSize: '0.9rem', color: '#5f6368', lineHeight: '1.5' }}>
                    Are you sure you want to cancel your laundry booking on <strong>{booking.bookingDate}</strong> ({booking.timeSlot})?
                </p>

                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem', marginTop: '1.5rem' }}>
                    <button
                        className="ui-btn"
                        onClick={onClose}
                        style={{ padding: '0.5rem 1rem', background: '#f1f3f4', border: 'none', borderRadius: '4px', cursor: 'pointer' }}
                    >
                        Keep booking
                    </button>
                    <button
                        className="ui-btn"
                        onClick={() => onConfirm(booking.id)}
                        style={{ padding: '0.5rem 1rem', background: '#c5221f', color: 'white', border: 'none', borderRadius: '4px', cursor: 'pointer' }}
                    >
                        Yes, cancel
                    </button>
                </div>
            </div>
        </div>
    );
}