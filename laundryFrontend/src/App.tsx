import { useState } from 'react';
import MainLayout from './components/MainLayout';
import BookingPage from './pages/BookingPage';
import MyBookingsPage from './pages/MyBookingsPage';
import AdminPage from './pages/AdminPage';
import './App.css'
import { useAuth } from './hooks/useAuth';
import LoginPage from './pages/LoginPage';

type PageKey = 'book' | 'my-bookings' | 'admin';

export default function App() {
  const { currentUser, authHeader, isLoading, error, login } = useAuth();
  const [activePage, setActivePage] = useState<PageKey>('book');

  const canAccessAdmin = 
    currentUser?.boardRole === 'ADMIN' ||
    currentUser?.boardRole === 'SUPER_ADMIN';
  
  const effectivePage: PageKey = 
    activePage === 'admin' && !canAccessAdmin ? 'book' : activePage;
  
  function handleNavigate(nextPage: PageKey) {
    if (nextPage === 'admin' && !canAccessAdmin) {
      setActivePage('book');
      return;
    }
    setActivePage(nextPage);
  };

  if (!currentUser || !authHeader) {
    return (
      <LoginPage 
        onLogin={login}
        isLoading={isLoading}
        error={error}
        onSuccess={() => setActivePage("book")}
      />
    );
  }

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