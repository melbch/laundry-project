import React from "react";

export type UserFormState = {
    id?: number;
    name: string;
    email: string;
    password: string;
    userType: string;
    boardRole: string;
    apartmentId: string;
    parked: boolean;
    leaseStartDate: string;
    leaseEndDate: string;
}

type ApartmentOption = {
    id: number;
    apartmentNumber: string;
};

type UserFormModalProps = {
    mode: 'create' | 'edit' | null;
    form: UserFormState;
    apartments: ApartmentOption[];
    isSuperAdmin: boolean;
    saving: boolean;
    onChange: React.Dispatch<React.SetStateAction<UserFormState>>;
    onClose: () => void;
    onSubmit: (e: React.FormEvent) => void;
}

export const UserFormModal: React.FC<UserFormModalProps> = ({
    mode, 
    form,
    apartments,
    isSuperAdmin,
    saving,
    onChange,
    onClose,
    onSubmit,
}) => {
    if (!mode) return null;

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
            <form
                onSubmit={onSubmit}
                style={{
                    width: '100%',
                    maxWidth: '480px',
                    background: '#ffffff',
                    borderRadius: '10px',
                    border: '1px solid #e2e8f0',
                    padding: '1.5rem',
                    boxShadow: '0 12px 30px rgba(15, 23, 42, 0.2)',
                    display: 'flex',
                    flexDirection: 'column',
                    gap: '0.85rem'
                }}
            >
                <h3 style={{ margin: 0, color: '#07172a'}}>
                    {mode === 'create' ? 'Add new user' : `Edit user: ${form.name}`}
                </h3>

                <label style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', fontSize: '0.85rem' }}>
                    Name
                    <input 
                        type="text"
                        required
                        value={form.name}
                        onChange={(e) => onChange((prev) => ({ ...prev, name: e.target.value }))}
                        style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                    />
                </label>

                <label style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', fontSize: '0.85rem' }}>
                    Email
                    <input 
                        type="email"
                        required
                        value={form.email}
                        onChange={(e) => onChange((prev) => ({ ...prev, email: e.target.value }))}
                        style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                    />
                </label>

                {mode === 'create' && (
                    <label style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', fontSize: '0.85rem' }}>
                        Initial password
                        <input 
                            type="password"
                            required
                            value={form.password}
                            onChange={(e) => onChange((prev) => ({ ...prev, password: e.target.value }))}
                            style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                        />
                    </label>
                )}

                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.75rem' }}>
                    <label style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', fontSize: '0.85rem' }}>
                        Resident type
                        <select
                            value={form.userType}
                            onChange={(e) => onChange((prev) => ({ ...prev, userType: e.target.value }))}
                            style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                        >
                            <option value="RESIDENT">RESIDENT</option>
                            <option value="SUBTENANT">SUBTENANT</option>
                        </select>
                    </label>

                    <label style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', fontSize: '0.85rem' }}>
                        Board role
                        <select
                            value={form.boardRole}
                            onChange={(e) => onChange((prev) => ({ ...prev, boardRole: e.target.value }))}
                            style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                        >
                            <option value="NONE">NONE</option>
                            <option value="ADMIN">ADMIN</option>
                            {isSuperAdmin && <option value="SUPER_ADMIN">SUPER ADMIN</option>}
                        </select>
                    </label>
                </div>

                <label style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', fontSize: '0.85rem' }}>
                    Apartment (move user)
                    <select
                        value={form.apartmentId}
                        onChange={(e) => onChange((prev) => ({ ...prev, apartmentId: e.target.value }))}
                        style={{ padding: '0.45rem 0.65rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                    >
                        <option value="">No apartment</option>
                        {apartments.map((apt) => (
                            <option key={apt.id} value={String(apt.id)}>
                                Apartment {apt.apartmentNumber}
                            </option>
                        ))}
                    </select>
                </label>

                {form.userType.toUpperCase() === 'SUBTENANT' && (
                    <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.75rem' }}>
                        <label style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', fontSize: '0.85rem' }}>
                            Lease start date
                            <input 
                                type="date"
                                value={form.leaseStartDate}
                                onChange={(e) => onChange((prev) => ({ ...prev, leaseStartDate: e.target.value }))}
                                style={{ padding: '0.42rem 0.65rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                            />
                        </label>

                        <label style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', fontSize: '0.85rem' }}>
                            Lease end date
                            <input 
                                type="date"
                                value={form.leaseEndDate}
                                onChange={(e) => onChange((prev) => ({ ...prev, leaseEndDate: e.target.value }))}
                                style={{ padding: '0.42rem 0.65rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                            />
                        </label>
                    </div>
                )}

                <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', fontSize: '0.85rem' }}>
                    <input 
                        type="checkbox"
                        checked={form.parked}
                        onChange={(e) => onChange((prev) => ({ ...prev, parked: e.target.checked }))}
                    />
                    Account parked (unavailable)
                </label>

                <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem', marginTop: '0.5rem' }}>
                    <button
                        type="button"
                        className="ui-btn"
                        disabled={saving}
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
                        disabled={saving}
                        style={{
                            padding: '0.45rem 0.85rem',
                            borderRadius: '6px',
                            border: '1px solid #1d4ed8',
                            background: '#2563eb',
                            color: '#ffffff',
                            cursor: 'pointer'
                        }}
                    >
                        {saving ? 'Saving...' : 'Save'}
                    </button>
                </div>
            </form>
        </div>
    );
};