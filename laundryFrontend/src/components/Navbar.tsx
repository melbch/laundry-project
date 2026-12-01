type Page = 'book' | 'my-bookings' | 'admin';

interface NavbarProps {
    activePage: Page;
    onNavigate: (page: Page) => void;
    canAccessAdmin?: boolean;
    rightElement?: React.ReactNode;
}

export default function Navbar({ activePage, onNavigate, canAccessAdmin = false, rightElement }: NavbarProps) {
    const linkStyle = (isActive: boolean) => ({
        padding: '0.5rem 1rem',
        cursor: 'pointer',
        border: 'none',
        borderBottom: isActive ? '3px solid #1a73e8' : '3px solid transparent',
        background: 'none',
        fontWeight: isActive ? 600 : 400,
        color: isActive ? '#1a73e8' : '#5f6368',
        fontSize: '1rem',
    });

    return(
        <nav style={{
            background: 'white',
            borderBottom: '1px solid #e0e0e0',
            padding: '0 2rem',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            height: '64px'
        }}>
            <div style={{ fontWeight: 700, fontSize: '1.2rem', color: '#202124' }}>
                Laundry
            </div>
            <div style={{ display: 'flex', gap: '1rem' }}>
                <button style={linkStyle(activePage === 'book')} onClick={() => onNavigate('book')}>
                    Make a booking
                </button>
                <button style={linkStyle(activePage === 'my-bookings')} onClick={() => onNavigate('my-bookings')}>
                    My bookings
                </button>
                {canAccessAdmin && (
                    <button style={linkStyle(activePage === 'admin')} onClick={() => onNavigate('admin')}>
                        Admin
                    </button>
                )}
            </div>

            {rightElement && <div>{rightElement}</div>}
        </nav>
    );
}