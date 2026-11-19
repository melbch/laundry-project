export interface ToastMessage {
    id: string;
    text: string;
    timestamp: string;
    type: 'cancellation' | 'watch' | 'general';
}

interface ToastContainerProps {
    toasts: ToastMessage[];
    onClose: (id: string) => void;
}

export default function ToastContainer({ toasts, onClose }: ToastContainerProps) {
    if (toasts.length === 0) return null;

    return(
        <div style={{
            position: 'fixed',
            bottom: '20px',
            right: '20px',
            zIndex: 9999,
            display: 'flex',
            flexDirection: 'column',
            gap: '10px',
            maxWidth: '350px',
            width: '100%',
        }}>
            {toasts.map((toast) => (
                <div key={toast.id} style={{
                    background: '#202124',
                    color: 'white',
                    padding: '12px 16px',
                    borderRadius: '8px',
                    boxShadow: '0 4px 12px rgba(0,0,0,0.15)',
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'flex-start',
                    borderLeft: `4px solid ${toast.type === 'cancellation' ? '#127333' : '#1a73e8'}`,
                    animation: 'fadeIn 0.3s ease-in-out'
                }}>
                    <div>
                        <div style={{ fontSize: '0.75rem', color: '#9aa0a6', marginBottom: '2px' }}>
                            {toast.type === 'cancellation' ? '🧺 Available time slot' : '🔔 Notification'} • {toast.timestamp}
                        </div>
                        <div style={{ fontSize: '0.9rem' }}>{toast.text}</div>
                    </div>
                    <button 
                        onClick={() => onClose(toast.id)} 
                        style={{
                            background: 'transparent',
                            border: 'none',
                            color: '#9aa0a6',
                            cursor: 'pointer',
                            fontSize: '1rem',
                            padding: '0 0 0 10px'
                        }}
                    >
                        ✕
                    </button>
                </div>
            ))}
        </div>
    );
}