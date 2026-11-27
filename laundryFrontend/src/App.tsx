import { useState } from 'react';
import MainLayout from './components/MainLayout';
import BookingPage from './pages/BookingPage';
import MyBookingsPage from './pages/MyBookingsPage';
import './App.css'

export default function App() {
  const [activePage, setActivePage] = useState<'book' | 'my-bookings'>('book');

  return (
    <MainLayout activePage={activePage} onNavigate={setActivePage}>
      {activePage === 'book' ? (
        <BookingPage onNavigateToMyBookings={() => setActivePage('my-bookings')} /> 
      ) : ( 
        <MyBookingsPage onNavigateToBooking={() => setActivePage('book')} />
      )}
    </MainLayout>
  );
}
