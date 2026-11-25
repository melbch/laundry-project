export interface BookingRequest {
    bookingDate: string;
    timeSlot: string;
    apartmentId: number;
    laundryRoomId: number;
}

export interface BookingResponse {
    id: number;
    bookingDate: string;
    timeSlot: string;
    apartmentId: number | null;
    apartmentNumber: string;
    userId: number | null;
    userName: string;
    userType: string | null;
    isBookedByMeOrHousehold: boolean;
    laundryRoomId: number;
    laundryRoomName: string;
    laundryRoomType: string;
}

export interface BookingWatchRequest {
    laundryRoomId: number,
    bookingDate: string,
    timeSlot: string;
}

export interface BookingWatchResponse {
    id: number,
    laundryRoomId: number,
    laundryRoomName: string,
    bookingDate: string,
    timeSlot: string;
}

export interface BookingWatchNotificationDto {
    laundryRoomId: number,
    laundryRoomName: string,
    bookingDate: string,
    timeSlot: string;
    message: string;
}

export interface LaundryRoom {
    id: number;
    name: string;
    isEmergency?: boolean;
}