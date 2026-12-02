import React, { useState, useEffect } from "react";
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { useAuth } from "../hooks/useAuth";
import Navbar from "./Navbar";
import ToastContainer from "./ToastContainer";
import type { ToastMessage } from "./ToastContainer";
import NotificationDropdown from "./NotificationDropdown";
import type { BookingWatchNotificationDto } from "../types/bookings";

type Page = 'book' | 'my-bookings' | 'admin';

interface MainLayoutProps {
    activePage: Page;
    onNavigate: (page: Page) => void;
    activeLaundryRoomId? : number;
    children: React.ReactNode;
}

function parseIncomingNotification(body: string, defaultType: ToastMessage['type']): ToastMessage {
    let notificationText = body;
    let notifType: ToastMessage['type'] = defaultType;

    try {
        const parsed = JSON.parse(body) as Partial<BookingWatchNotificationDto> & { type?: ToastMessage['type'] };
        if (parsed && typeof parsed === 'object') {
            notificationText = typeof parsed.message === 'string' && parsed.message.trim()
                ? parsed.message
                : body;
            notifType = defaultType === 'watch' ? 'watch' : (parsed.type ?? defaultType);
        }
    } catch {
        notificationText = body;
        if (notificationText.toLowerCase().includes("cancelled")) {
            notifType = 'cancellation';
        }
    }

    const id = typeof crypto !== 'undefined' && 'randomUUID' in crypto
        ? crypto.randomUUID()
        : `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;

    return {
        id,
        text: notificationText,
        timestamp: new Date().toLocaleTimeString('sv-SE', { hour: "2-digit", minute: '2-digit' }),
        type: notifType,
    };
}

const TEST_USERS = [
    { name: "Anna Andersson (resident)", email: "anna@example.com" },
    { name: "Erik Eriksson (admin)", email: "erik@example.com" },
    { name: "Johan Subtenanter (subtenant)", email: "johan@example.com" },
    { name: "Lisa Larsson (superadmin)", email: "lisa@example.com" },
    { name: "Frida Fredriksson (resident)", email: "frida@example.com" },
    { name: "Adam Adamsson (parked resident)", email: "adam@example.com" },
];

export default function MainLayout({ activePage, onNavigate, children, activeLaundryRoomId = 1 }: MainLayoutProps) {
    const { currentUser, authHeader, login, logout } = useAuth();
    const canAccessAdmin =
        currentUser?.boardRole === 'ADMIN' ||
        currentUser?.boardRole == 'SUPER_ADMIN';
    const [notifications, setNotifications] = useState<ToastMessage[]>([]);
    const [activeToasts, setActiveToasts] = useState<ToastMessage[]>([]);

    useEffect(() => {
        if (!authHeader || !currentUser?.id) {
            return;
        }
        
        const userId = currentUser.id;
        const targetRoomId = activeLaundryRoomId;
        const timers = new Set<ReturnType<typeof setTimeout>>();

        const pushNotifications = (notif: ToastMessage) => {
            setNotifications((prev) => [notif, ...prev]);
            setActiveToasts((prev) => [...prev, notif]);

            const timer = setTimeout(() => {
                timers.delete(timer);
                setActiveToasts((prev) => prev.filter((t) => t.id !== notif.id));
            }, 5000);
            timers.add(timer);

            window.dispatchEvent(new Event("laundry:schedule-updated"));
        };
      
        const stompClient = new Client({
            webSocketFactory: () => new SockJS('http://localhost:8080/ws'),
            connectHeaders: {
                Authorization: authHeader,
            },
            onConnect: () => {
                console.log(`Global WebSocket connected for user ${userId}!`);
      
                stompClient.subscribe(`/topic/laundry-room/${targetRoomId}`, (message) => {
                    try {
                        const parsed = JSON.parse(message.body) as {
                            type?: string;
                            message?: string;
                            cancelledByUserId?: number;
                        };

                        if (parsed.type === "SCHEDULE_UPDATED") {
                            window.dispatchEvent(new Event("laundry:schedule-updated"));
                            return;
                        }

                        if (parsed.cancelledByUserId !== undefined && parsed.cancelledByUserId === userId) {
                            window.dispatchEvent(new Event("laundry:schedule-updated"));
                            return;
                        }
                    } catch {
                        // plain text message, handled below
                    }

                    const notif = parseIncomingNotification(message.body, 'general');
                    pushNotifications(notif);
                });

                stompClient.subscribe(`/topic/users/${userId}/watches`, (message) => {
                    const notif = parseIncomingNotification(message.body, 'watch');
                    pushNotifications(notif);
                });
            },
            onStompError: (frame) => {
                console.error('STOMP error:', frame.headers['message'], frame.body);
            },
        });
      
        stompClient.activate();
      
        return () => {
            timers.forEach((timer) => clearTimeout(timer));
            timers.clear();
            void stompClient.deactivate();
        };
    }, [currentUser?.id, authHeader, activeLaundryRoomId]);
    
    const handleCloseToast = (id: string) => {
      setActiveToasts((prev) => prev.filter((t) => t.id !== id));
    };
    
    const handleClearAllNotification = () => {
      setNotifications([]);
    };

    const handleLogout = () => {
        setNotifications([]);
        setActiveToasts([]);
        logout();
    };

    return (
        <div style={{ backgroundColor: '#f4f4f9', minHeight: '100vh', fontFamily: 'system-ui, sans-serif' }}>
            <Navbar 
              activePage={activePage} 
              onNavigate={onNavigate} 
              canAccessAdmin={canAccessAdmin}
              rightElement={
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', background: '#f8f9fa', padding: '0.35rem 0.7rem', borderRadius: '6px', border: '1px solid #e0e0e0' }}>
                        <span style={{ fontSize: '0.8rem', fontWeight: 500, color: '#3c4043' }}>Logged in as:</span>
                        <select
                            value={currentUser?.email ?? ""}
                            onChange={(e) => login(e.target.value, "password123")}
                            style={{ padding: '0.25rem', borderRadius: '4px', border: '1px solid #ccc'}}
                        >
                            {TEST_USERS.map(u => (
                                <option key={u.email} value={u.email}>{u.name}</option>
                            ))}
                        </select>
                    </div>
                
                    <NotificationDropdown 
                      notifications={notifications}
                      onClearAll={handleClearAllNotification}
                    />

                    <button
                        type="button"
                        className="ui-btn"
                        onClick={handleLogout}
                        style={{
                            padding: '0.35rem 0.7rem',
                            borderRadius: '6px',
                            border: '1px solid #d0d7de',
                            background: '#ffffff',
                            color: '#1f2328',
                            fontSize: '0.8rem',
                            fontWeight: 600,
                            cursor: 'pointer'
                        }}
                    >
                        Log out
                    </button>
                </div>
              }
            />
            
            <main style={{ maxWidth: '1100px', margin: '2rem auto', padding: '0 1.5rem' }}>
              {children}
            </main>
    
            <ToastContainer toasts={activeToasts} onClose={handleCloseToast} />
        </div>
    )
}