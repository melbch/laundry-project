import { useEffect, useState } from "react";
import { Client } from "@stomp/stompjs";
import SockJS from "sockjs-client";

interface NotificationItem {
    id: string;
    text: string;
    timestamp: string;
}

interface LaundryLiveProps {
    laundryRoomId: number;
}

export default function LaundryLive({ laundryRoomId }: LaundryLiveProps) {
    const [status, setStatus] = useState<string>('Connecting...');
    const [notifications, setNotifications] = useState<NotificationItem[]>([]);

    useEffect(() => {
        const socket = new SockJS('http://localhost:8080/ws');

        const stompClient = new Client({
            webSocketFactory: () => socket,
            debug: (str) => {
                console.log(str);
            },
            onConnect: () => {
                setStatus('WebSocket connected!');

                stompClient.subscribe(`/topic/laundry-room/${laundryRoomId}`, (message) => {
                    console.log('Recieved message:', message.body);

                    let notificationText = message.body;

                    try {
                        const parsed = JSON.parse(message.body);
                        if (parsed && typeof parsed === 'object') {
                            notificationText = parsed.message || message.body;
                        }
                    } catch {
                        notificationText = message.body;
                    }

                    const newNotification: NotificationItem = {
                        id: Date.now().toString(),
                        text: notificationText,
                        timestamp: new Date().toLocaleTimeString('sv-SE'),
                    };

                    setNotifications((prev) => [newNotification, ...prev].slice(0, 10));
                });
            },
            onDisconnect: () => {
                setStatus('WebSocket closed.');
            },
        });

        stompClient.activate();

        return () => {
            stompClient.deactivate();
        };
    }, [laundryRoomId]);

    return (
        <div>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.5rem' }}>
                <h2 style={{ margin: 0, fontSize: '1.25rem' }}>Laundry 1 - Live-feed</h2>
                <span style={{
                    fontSize: '0.85rem',
                    padding: '0.25rem 0.75rem',
                    borderRadius: '12px',
                    backgroundColor: status.includes('connected') ? '#e6f4ea' : '#fce8e6',
                    color: status.includes('connected') ? '#137333' : '#c5221f',
                    fontWeight: 500
                }}>
                    {status}
                </span>
            </div>

            <div style={{
                background: '#f8f9fa',
                border: '1px solid #e9ecef',
                borderRadius: '6px',
                padding: '1rem',
                minHeight: '150px',
                maxHeight: '300px',
                msOverflowY: 'auto'
            }}>
                {notifications.length === 0 ? (
                    <p style={{ color: '#6c757d', textAlign: 'center', margin: '2rem', fontStyle: 'italic' }}>
                        No notifications recieved yet. They'll show up here in real-time...
                    </p>    
                ) : (
                    <ul style={{ listStyle: 'none', padding: 0, margin: 0 }}>
                        {notifications.map((item) => (
                            <li key={item.id} style={{
                                background: 'white',
                                padding: '0.75rem',
                                borderRadius: '4px',
                                marginBottom: '0.5rem',
                                borderLeft: '4px solid #1a73e8',
                                boxShadow: '0 1px 3px rgba(0,0,0,0.5)'
                            }}>
                                <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.75rem', color: '#5f6368', marginBottom: '0.25rem' }}>
                                    <span>{item.text.includes("cancelled") ? "🧺 Available time slot" : "🔔 Notification"}</span>
                                    <span>{item.timestamp}</span>
                                </div>
                                <div style={{ fontSize: '0.95rem', color: '#202124'}}>
                                    {item.text}
                                </div>
                            </li>
                        ))}
                    </ul>
                )}
            </div>
        </div>
    );
}