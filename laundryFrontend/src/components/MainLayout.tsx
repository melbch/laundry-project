import React, { useState, useEffect } from "react";
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import Navbar from "./Navbar";
import ToastContainer from "./ToastContainer";
import type { ToastMessage } from "./ToastContainer";
import NotificationDropdown from "./NotificationDropdown";

type Page = 'book' | 'my-bookings';

interface MainLayoutProps {
    activePage: Page;
    onNavigate: (page: Page) => void;
    children: React.ReactNode;
}

export default function MainLayout({ activePage, onNavigate, children }: MainLayoutProps) {
    const [notifications, setNotifications] = useState<ToastMessage[]>([]);
    const [activeToasts, setActiveToasts] = useState<ToastMessage[]>([]);

    useEffect(() => {
        const socket = new SockJS('http://localhost:8080/ws');
        const laundryRoomId = 1;
      
        const stompClient = new Client({
            webSocketFactory: () => socket,
            onConnect: () => {
                console.log('Global WebSocket connected for notifications!');
      
                stompClient.subscribe(`/topic/laundry-room/${laundryRoomId}`, (message) => {
                    let notificationText = message.body;
                    let notifType: 'cancellation' | 'watch' | 'general' = 'general';
      
                    try {
                        const parsed = JSON.parse(message.body);
                        if (parsed && typeof parsed === 'object') {
                            notificationText = parsed.message || message.body;
                            notifType = 'watch';
                        }
                    } catch {
                        notificationText = message.body;
                        if (notificationText.toLowerCase().includes("cancelled")) {
                            notifType = 'cancellation';
                        }
                    }
      
                    const newNotif: ToastMessage = {
                        id: Date.now().toString(),
                        text: notificationText,
                        timestamp: new Date().toLocaleTimeString('sv-SE', { hour: '2-digit', minute: '2-digit' }),
                        type: notifType,
                    };
      
                    setNotifications((prev) => [newNotif, ...prev]);
                    setActiveToasts((prev) => [...prev, newNotif]);
                      
                    setTimeout(() => {
                        setActiveToasts((prev) => prev.filter((t) => t.id !== newNotif.id));
                    }, 5000);
                });
            },
        });
      
        stompClient.activate();
      
        return () => {
            stompClient.deactivate();
        };
    }, []);
    
    const handleCloseToast = (id: string) => {
      setActiveToasts((prev) => prev.filter((t) => t.id !== id));
    };
    
    const handleClearAllNotification = () => {
      setNotifications([]);
    };

    return (
        <div style={{ backgroundColor: '#f4f4f9', minHeight: '100vh', fontFamily: 'system-ui, sans-serif' }}>
            <Navbar 
              activePage={activePage} 
              onNavigate={onNavigate} 
              rightElement={
                <NotificationDropdown 
                  notifications={notifications}
                  onClearAll={handleClearAllNotification}
                />
              }
            />
            
            <main style={{ maxWidth: '1100px', margin: '2rem auto', padding: '0 1.5rem' }}>
              {children}
            </main>
    
            <ToastContainer toasts={activeToasts} onClose={handleCloseToast} />
        </div>
    )
}