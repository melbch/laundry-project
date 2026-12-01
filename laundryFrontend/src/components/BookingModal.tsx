import { useState } from "react";

interface DayOption {
    dateString: string;
    label: string;
}

interface BookingModalProps {
    date: string;
    startSlot: string;
    isEmergency?: boolean;
    title?: string;
    confirmLabel?: string;
    initialDuration?: number;
    availableDates?: DayOption[];
    onDateChange?: (newDate: string) => void;
    availableStartSlots?: string[];
    maxDuration?: number;
    error?: string | null;
    onClearError?: () => void;
    onClose: () => void;
    onConfirm: (duration: number, selectedStartSlot: string) => void;
}

export default function BookingModal({ 
    date, 
    startSlot, 
    isEmergency,
    title = "Book a laundry time",
    confirmLabel = "Confirm booking",
    initialDuration = 1,
    availableDates,
    onDateChange,
    availableStartSlots,
    maxDuration,
    error, 
    onClearError, 
    onClose, 
    onConfirm 
}: BookingModalProps) {
    const emergencyMode = Boolean(isEmergency || maxDuration === 1);
    const [selectedStartSlot, setSelectedStartSlot] = useState<string>(startSlot);
    const [duration, setDuration] = useState<number>(emergencyMode ? 1 : (initialDuration ?? 1));

    const startHourStr = selectedStartSlot.split("-")[0];
    const startHourNum = parseInt(startHourStr.split(":")[0], 10);

    const endHourNum = startHourNum + duration;
    const formattedEndTime = `${String(endHourNum).padStart(2, '0')}:00`;

    const handleSubmit = () => {
        if (emergencyMode) {
            onConfirm(1, startSlot);
            return;
        }
        onConfirm(duration, selectedStartSlot);
    }

    return (
        <div style={{
            position: 'fixed', top: 0, left: 0, right: 0, bottom: 0,
            background: 'rgba(0,0,0,0.5)', display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 1000
        }}>
            <div style={{ background: 'white', padding: '2rem', borderRadius: '8px', width: '320px', boxShadow: '0 4px 12px rgba(0,0,0,0.15)' }}>
                <h3 style={{ marginTop: 0 }}>{emergencyMode ? "Confirm emeregency booking" : title}</h3>

                <div style={{ fontSize: '0.9rem', color: '#666', margin: '0.5rem 0 1.25rem 0' }}>
                    {!emergencyMode && availableDates && onDateChange ? (
                        <div style={{ marginBottom: '0.5rem' }}>
                            <label style={{ display: 'block', fontWeight: 500, marginBottom: '0.2rem' }}>
                                Date: 
                            </label>
                            <select
                                value={date}
                                onChange={(e) => {
                                    onDateChange(e.target.value);
                                    onClearError?.();
                                }}
                                style={{ width: "100%", padding: '0.45rem', borderRadius: '4px', border: '1px solid #ccc'}}
                            >
                                {availableDates.map((d) => (
                                    <option key={d.dateString} value={d.dateString}>
                                        {d.label}
                                    </option>
                                ))}
                            </select>
                        </div>
                    ) : (
                        <div><strong>Date:</strong> {date}</div>
                    )}

                    {!emergencyMode && availableStartSlots && availableStartSlots.length > 0 ? (
                        <div style={{ marginBottom: '0.6rem' }}>
                            <label style={{ display: 'block', fontWeight: 500, marginBottom: '0.25rem' }}>
                                Start time:
                            </label>
                            <select
                                value={selectedStartSlot}
                                onChange={(e) => {
                                    setSelectedStartSlot(e.target.value);
                                    onClearError?.();
                                }}
                                style={{ width: '100%', padding: '0.45rem', borderRadius: '4px', border: '1px solid #ccc' }}
                            >
                                {availableStartSlots.map((slot) => (
                                    <option key={slot} value={slot}>
                                        {slot.split("-")[0]}
                                    </option>
                                ))}
                            </select>
                        </div>
                    ) : (
                        <div><strong>Start time:</strong> {startHourStr}</div>
                    )}

                    <div>
                        <strong>End time:</strong>{" "}
                        <span style={{ color: '#137333', fontWeight: 'bold' }}>{formattedEndTime}</span>
                    </div>

                    {emergencyMode && (
                        <div style={{ marginTop: '0.5rem', fontSize: '0.8rem', color: '#a50e0e' }}>
                            Fixed 1-hour slot (same-day only).
                        </div>
                    )}
                </div>

                {!emergencyMode && (
                    <>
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
                    </>
                )}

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
                        type="button"
                        className="ui-btn"
                        onClick={onClose}
                        style={{ padding: '0.5rem 1rem', background: '#f1f3f4', border: 'none', borderRadius: '4px', cursor: 'pointer' }}
                    >
                        Cancel
                    </button>
                    <button
                        type="button"
                        className="ui-btn"
                        onClick={handleSubmit}
                        style={{ padding: '0.5rem 1rem', background: '#137333', color: 'white', border: 'none', borderRadius: '4px', cursor: 'pointer' }}
                    >
                        {confirmLabel}
                    </button>
                </div>
            </div>
        </div>
    );
}