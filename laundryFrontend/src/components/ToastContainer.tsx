export type ToastType = 'cancellation' | 'watch' | 'general' | 'success' | 'error';

export interface ToastMessage {
    id: string;
    text: string;
    timestamp: string;
    type: ToastType;
}

interface ToastContainerProps {
    toasts: ToastMessage[];
    onClose: (id: string) => void;
    placement?: 'bottom-right' | 'bottom-left'
}

function getToastAccentColor(type: ToastMessage['type']): string {
    switch (type) {
        case 'error':
            return '#c5221f';
        case 'success':
        case 'cancellation':
            return '#137333';
        case 'watch':
            return '#1a73e8';
        case 'general':
        default:
            return '#8ab4f8';
    }
}

function getToastHeader(type: ToastMessage['type']): { label: string; color: string } {
    switch (type) {
        case 'error':
            return { label: '⚠️ Error', color: '#f28b82'};
        case 'success':
            return { label: '✓ Done', color: '#81c995'};
        case 'cancellation':
            return { label: '🧺 Available time slot', color: '#81c995'};
        case 'watch':
            return { label: '👁️ Watch', color: '#8ab4f8'};
        case 'general':
        default:
            return { label: '🔔 Notification', color: '#9aa0a6'};
    }
}

export default function ToastContainer({ toasts, onClose, placement = 'bottom-right' }: ToastContainerProps) {
    if (toasts.length === 0) return null;

    return(
        <div style={{
            position: 'fixed',
            bottom: '20px',
            ...(placement === 'bottom-left' ? { left: '20px' } : { right: '20px' }),
            zIndex: 9999,
            display: 'flex',
            flexDirection: 'column',
            gap: '10px',
            maxWidth: '350px',
            width: '100%',
        }}>
            {toasts.map((toast) => {
                const accentColor = getToastAccentColor(toast.type);
                const header = getToastHeader(toast.type);
                
                return (
                    <div 
                        key={toast.id} 
                        style={{
                            background: '#202124',
                            color: 'white',
                            padding: '12px 16px',
                            borderRadius: '8px',
                            boxShadow: '0 4px 12px rgba(0,0,0,0.15)',
                            display: 'flex',
                            justifyContent: 'space-between',
                            alignItems: 'flex-start',
                            borderLeft: `4px solid ${accentColor}`,
                            animation: 'fadeIn 0.3s ease-in-out'
                        }}
                    >
                        <div>
                            <div style={{ fontSize: '0.75rem', color: header.color, marginBottom: '2px', fontWeight: 500 }}>
                                {header.label}{' '} 
                                <span style={{ color: '#9aa0a6', marginBottom: '2px', fontWeight: 400 }}>{toast.timestamp}</span>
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
                )
            })}
        </div>
    );
}