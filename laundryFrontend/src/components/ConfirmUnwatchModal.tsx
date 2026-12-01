import { useState } from "react";
import type { BookingResponse } from "../types/bookings";

interface ConfirmUnwatchModalProps {
    booking: BookingResponse;
    watchId: number,
    onClose: () => void;
    onConfirm: (watchId: number, booking: BookingResponse) => Promise<void> | void;
}

export default function ConfirmUnwatchModal({
    booking,
    watchId,
    onClose,
    onConfirm,
}: ConfirmUnwatchModalProps) {
    const [isSubmitting, setIsSubmitting] = useState(false);

    const handleConfirmClick = async () => {
        setIsSubmitting(true);
        try {
            await onConfirm(watchId, booking);
        } finally {
            setIsSubmitting(false);
        }
    };

    return (
        <div
            style={{
                position: 'fixed',
                inset: 0,
                backgroundColor: 'rgba(0,0,0,0.45)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                zIndex: 1000
            }}
        >
            <div
                style={{
                    background: 'white',
                    padding: '1.5rem',
                    borderRadius: '8px',
                    width: '100%',
                    maxWidth: '400px',
                    boxShadow: '0 4px 16px rgba(0,0,0,0.2)'
                }}
            >
                <h3 style={{ marginTop: 0, marginBottom: '0.75rem' }}>
                    Remove watch?
                </h3>

                <p style={{ marginTop: 0, marginBottom: '1rem', fontSize: '0.9rem', color: '#3c4043'}}>
                    Stop watching{" "}
                    <strong>
                        {booking.bookingDate} ({booking.timeSlot})
                    </strong>
                    ? You will no longer be personally notified if this time slot becomes available.
                </p>

                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                    <button
                        type="button"
                        className="ui-btn"
                        disabled={isSubmitting}
                        onClick={onClose}
                        style={{
                            padding: '0.45rem 0.9rem',
                            borderRadius: '4px',
                            border: '1px solid #dadce0',
                            background: 'white',
                            color: '#3c4043',
                            cursor: isSubmitting ? 'default' : 'pointer'
                        }}
                    >
                        Keep watching
                    </button>

                    <button
                        type="button"
                        className="ui-btn"
                        disabled={isSubmitting}
                        onClick={handleConfirmClick}
                        style={{
                            padding: '0.45rem 0.9rem',
                            borderRadius: '4px',
                            border: '1px solid #c5221f',
                            background: '#c5221f',
                            color: 'white',
                            cursor: isSubmitting ? 'default' : 'pointer'
                        }}
                    >
                        {isSubmitting ? 'Removing...' : "Remove watch"}
                    </button>
                </div>
            </div>
        </div>
    );
}