import { useState, useRef, useEffect } from "react";
import type { ToastMessage } from "./ToastContainer";

interface NotificationDropdownProps {
    notifications: ToastMessage[];
    onClearAll: () => void;
}

export default function NotificationDropdown({ notifications, onClearAll }: NotificationDropdownProps) {
    const [isOpen, setIsOpen] = useState(false);
    const dropdownRef = useRef<HTMLDivElement>(null);

    useEffect(() => {
        function handleClickOutside(event: MouseEvent) {
            if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
                setIsOpen(false);
            }
        }
        document.addEventListener('mousedown', handleClickOutside);
        return () => document.removeEventListener('mousedown', handleClickOutside);
    }, []);

    return (
        <div style={{ position: 'relative' }} ref={dropdownRef}>
            <button
                className="ui-btn"
                onClick={() => setIsOpen(!isOpen)}
                style={{
                    background: 'transparent',
                    border: '1px solid #dadce0',
                    borderRadius: '50%',
                    width: '40px',
                    height: '40px',
                    cursor: 'pointer',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    position: 'relative',
                    fontSize: '1.2rem'
                }}
            >
                🔔
                {notifications.length > 0 && (
                    <span style={{
                        position: 'absolute',
                        top: '-5px',
                        right: '-5px',
                        background: '#c5221f',
                        color: 'white',
                        fontSize: '0.7rem',
                        fontWeight: 'bold',
                        borderRadius: '10px',
                        padding: '2px 6px'
                    }}>
                        {notifications.length}
                    </span>
                )}
            </button>

            {isOpen && (
                <div style={{
                    position: 'absolute',
                    right: 0,
                    top: '50px',
                    width: '320px',
                    background: 'white',
                    border: '1px solid #e9ecef',
                    borderRadius: '8px',
                    boxShadow: '0 4px 12px rgba(0,0,0,0.15)',
                    zIndex: 1000,
                    overflow: 'hidden'
                }}>
                    <div style={{
                        padding: '12px 16px',
                        borderBottom: '1px solid #e9ecef',
                        display: 'flex',
                        justifyContent: 'space-between',
                        alignItems: 'center',
                        background: '#f8f9fa'
                    }}>
                        <span style={{ fontWeight: 'bold', fontSize: '0.9rem' }}>Notifications</span>
                        {notifications.length > 0 && (
                            <button
                                onClick={onClearAll}
                                style={{ background: 'none', border: 'none', color: '#1a73e8', fontSize: '0.8rem', cursor: 'pointer' }}
                            >
                                Clear all
                            </button>
                        )}
                    </div>

                    <div style={{ maxHeight: '300px', overflowY: 'auto' }}>
                        {notifications.length === 0 ? (
                            <p style={{ textAlign: 'center', color: '#6c757d', padding: '2rem 1rem', fontSize: '0.85rem', margin: 0 }}>
                                No new notifications
                            </p>    
                        ) : (
                            <ul style={{ listStyle: 'none', padding: 0, margin: 0 }}>
                                {notifications.map((item) => (
                                    <li key={item.id} style={{
                                        padding: '10px 16px',
                                        borderBottom: '1px solid #f1f3f4',
                                        fontSize: '0.85rem',
                                    }}>
                                        <div style={{ display: 'flex', justifyContent: 'space-between', color: '#5f6368', fontSize: '0.7rem', marginBottom: '2px' }}>
                                            <span>{item.type === 'cancellation' ? 'Available time slot' : 'Queue notification'}</span>
                                            <span>{item.timestamp}</span>
                                        </div>
                                        <div style={{ color: '#202124' }}>{item.text}</div>
                                    </li>
                                ))}
                            </ul>
                        )}
                    </div>
                </div>
            )}
        </div>
    );
}