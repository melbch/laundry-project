import { useState } from 'react';
import MainLayout from './components/MainLayout';
import BookingPage from './pages/BookingPage';
import MyBookingsPage from './pages/MyBookingsPage';
import AdminPage from './pages/AdminPage';
import './App.css'
import { useAuth } from './hooks/useAuth';

type ActivePage = 'book' | 'my-bookings' | 'admin';

export default function App() {
  const { currentUser } = useAuth();
  const [activePage, setActivePage] = useState<ActivePage>('book');

  const canAccessAdmin = 
    currentUser?.boardRole === 'ADMIN' ||
    currentUser?.boardRole === 'SUPER_ADMIN';
  
  const effectivePage: ActivePage = activePage === 'admin' && !canAccessAdmin ? 'book' : activePage;

  const handleNavigate = (page: ActivePage) => {
    if (page === 'admin' && !canAccessAdmin) {
      setActivePage('book');
      return;
    }
    setActivePage(page);
  };

  return (
    <MainLayout activePage={effectivePage} onNavigate={handleNavigate}>
      {effectivePage === 'book' && (
        <BookingPage onNavigateToMyBookings={() => setActivePage('my-bookings')} /> 
      )}
      {effectivePage === 'my-bookings' && ( 
        <MyBookingsPage onNavigateToBooking={() => setActivePage('book')} />
      )}
      {effectivePage === 'admin' && canAccessAdmin && <AdminPage />}
    </MainLayout>
  );
}