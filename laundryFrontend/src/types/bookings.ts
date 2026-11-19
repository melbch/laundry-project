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