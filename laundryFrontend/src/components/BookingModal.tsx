import { useState } from "react";

interface BookingModalProps {
    date: string;
    startSlot: string;
    error?: string | null;
    onClearError?: () => void;
    onClose: () => void;
    onConfirm: (duration: number) => void;
}

export default function BookingModal({ date, startSlot, error, onClearError, onClose, onConfirm }: BookingModalProps) {
    const [duration, setDuration] = useState<number>(1);
    const startHourStr = startSlot.split("-")[0];
    const startHourNum = parseInt(startHourStr.split(":")[0], 10);

    const endHourNum = startHourNum + duration;
    const formattedEndTime = `${String(endHourNum).padStart(2, '0')}:00`;

    return (
        <div style={{
            position: 'fixed', top: 0, left: 0, right: 0, bottom: 0,
            background: 'rgba(0,0,0,0.5)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 1000
        }}>
            <div style={{ background: 'white', padding: '2rem', borderRadius: '8px', width: '320px', boxShadow: '0 4px 12px rgba(0,0,0,0.15)' }}>
                <h3>Book a laundry time</h3>
                <div style={{ fontSize: '0.9rem', color: '#666', margin: '0.5rem 0 1rem 0' }}>
                    <div><strong>Date:</strong> {date} <br/></div>
                    <div><strong>Start time:</strong> {startHourStr}</div>
                    <div><strong>End time:</strong> <span style={{ color: '#137333', fontWeight: 'bold' }}>{formattedEndTime}</span></div>
                </div>

                <label style={{ display: 'block', marginBottom: '0.5rem', fontWeight: 500, fontSize: '0.9rem'}}>
                    Choose length (1-4 hours):
                </label>
                <select
                    value={duration}
                    onChange={(e) => {
                        setDuration(Number(e.target.value));
                        onClearError?.();
                    }}
                    style={{ width: '100%', padding: '0.5rem', marginBottom: '1.5rem', borderRadius: '4px', border: '1px solid #ccc' }}
                >
                    <option value={1}>1 hour</option>
                    <option value={2}>2 hour</option>
                    <option value={3}>3 hour</option>
                    <option value={4}>4 hour</option>
                </select>

                {error && (
                    <div
                        role="alert"
                        style={{
                            marginBottom: '1rem',
                            padding: '0.5rem 0.75rem',
                            borderRadius: '4px',
                            background: '#fce8e6',
                            color: '#c5221f',
                            border: '1px solid #f6aea9',
                            fontSize: '0.82rem'
                        }}
                    >
                        {error}
                    </div>
                )}

                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                    <button
                        onClick={onClose}
                        style={{ padding: '0.5rem 1rem', background: '#f1f3f4', border: 'none', borderRadius: '4px', cursor: 'pointer' }}
                    >
                        Cancel
                    </button>
                    <button
                        onClick={() => onConfirm(duration)}
                        style={{ padding: '0.5rem 1rem', background: '#137333', color: 'white', border: 'none', borderRadius: '4px', cursor: 'pointer' }}
                    >
                        Confirm booking
                    </button>
                </div>
            </div>
        </div>
    );
}