import http from 'k6/http';
import encoding from 'k6/encoding';
import { check } from 'k6';

export const options = {
    scenarios: {
        simultaneous_booking: {
            executor: 'per-vu-iterations',
            vus: 5,
            iterations: 1,
            maxDuration: '30s',
        },
    },
};

const users = [
    { email: 'anna@example.com', apartmentId: 1 },
    { email: 'erik@example.com', apartmentId: 1 },
    { email: 'johan@example.com', apartmentId: 1 },
    { email: 'lisa@example.com', apartmentId: 2 },
    { email: 'frida@example.com', apartmentId: 3 },
];

function basicAuthHeader(email, password) {
    return `Basic ${encoding.b64encode(`${email}:${password}`)}`;
}

export default function () {
    const user = users[(__VU - 1) % users.length];
    const url = 'http://localhost:8080/api/bookings';
    const payload = JSON.stringify({
        bookingDate: '2026-12-05',
        timeSlot: '08:00-10:00',
        apartmentId: user.apartmentId,
        laundryRoomId: 1,
    });

    const params = {
        headers: {
            'Content-Type': 'application/json',
            Authorization: basicAuthHeader(user.email, 'password123'),
        },
    };

    const res = http.post(url, payload, params);

    check(res, {
        'not 401/403': (r) => r.status !== 401 && r.status !== 403,
        'no 5xx error': (r) => r.status < 500,
    });

    console.log(`VU ${__VU} (${user.email}, apt=${user.apartmentId}) -> status ${res.status}`);
}