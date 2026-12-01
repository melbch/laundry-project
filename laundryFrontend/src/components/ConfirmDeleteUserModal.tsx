import React from "react";

type ConfirmDeleteUserModalProps = {
    user: { id: number; name?: string | null; email?: string | null} | null;
    deleting: boolean;
    onClose: () => void;
    onConfirm: () => void;
};

export const ConfirmDeleteUserModal: React.FC<ConfirmDeleteUserModalProps> = ({
    user,
    deleting,
    onClose,
    onConfirm,
}) => {
    if (!user) return null;

    return (
        <div
            style={{
                position: 'fixed',
                inset: 0,
                background: 'rgba(15, 23, 42, 0.45)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                padding: '1rem',
                zIndex: 1000
            }}
        >
            <div
                style={{
                    width: '100%',
                    maxWidth: '400px',
                    background: '#ffffff',
                    borderRadius: '10px',
                    border: '1px solid #e2e8f0',
                    padding: '1.5rem',
                    boxShadow: '0 12px 30px rgba(15, 23, 42, 0.2)'
                }}
            >
                <h3 style={{ marginTop: 0, color: '#991b1b' }}>Delete user</h3>
                <p style={{ fontSize: '0.rem', color: '#334155'}}>
                    Are you sure you want to remove <strong>{user.name}</strong> ({user.email})?
                </p>
                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem', marginTop: '1rem' }}>
                    <button
                        type="button"
                        className="ui-btn"
                        disabled={deleting}
                        onClick={onClose}
                        style={{
                            padding: '0.45rem 0.85rem',
                            borderRadius: '6px',
                            border: '1px solid #cbd5e1',
                            background: '#ffffff',
                            cursor: 'pointer'
                        }}
                    >
                        Cancel
                    </button>
                     <button
                        type="submit"
                        className="ui-btn"
                        disabled={deleting}
                        onClick={onConfirm}
                        style={{
                            padding: '0.45rem 0.85rem',
                            borderRadius: '6px',
                            border: '1px solid #fca5a5',
                            background: '#dc2626',
                            color: '#ffffff',
                            fontWeight: 600,
                            cursor: 'pointer'
                        }}
                    >
                        {deleting ? 'Deleting...' : 'Delete'}
                    </button>
                </div>
            </div>
        </div>
    );
};