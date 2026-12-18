package com.deskhub.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.service.BookingService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BookingController.class)
class BookingControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @MockBean
  private BookingService bookingService;

  @Test
  void listBookings_passesZoneTypeStatusAndQuery() throws Exception {
    Zone zone = new Zone();
    zone.setId(5L);
    zone.setName("Private Booth 1");
    zone.setZoneType(ZoneType.PRIVATE);

    Booking booking = new Booking();
    booking.setId(3L);
    booking.setZone(zone);
    booking.setCustomerName("Pham Gia Huy");
    booking.setStatus(BookingStatus.ACTIVE);
    booking.setStartDate(LocalDate.of(2026, 12, 10));
    booking.setEndDate(LocalDate.of(2026, 12, 16));

    when(bookingService.listBookings("ACTIVE", "PRIVATE", "huy")).thenReturn(List.of(booking));

    mockMvc.perform(get("/api/bookings")
            .param("status", "ACTIVE")
            .param("zoneType", "PRIVATE")
            .param("q", "huy"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bookings[0].id").value(3))
        .andExpect(jsonPath("$.bookings[0].zone.zoneType").value("PRIVATE"));
  }

  @Test
  void listBookings_returns400OnInvalidZoneType() throws Exception {
    when(bookingService.listBookings(null, "VIP", null))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Loại khu không hợp lệ"));

    mockMvc.perform(get("/api/bookings").param("zoneType", "VIP"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Loại khu không hợp lệ"));
  }

  @Test
  void checkInBooking_returns200OnSuccess() throws Exception {
    Booking booking = new Booking();
    booking.setId(1L);
    booking.setStatus(BookingStatus.ACTIVE);

    when(bookingService.checkInBooking(1L)).thenReturn(booking);

    mockMvc.perform(post("/api/bookings/1/checkin"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.booking.id").value(1))
        .andExpect(jsonPath("$.booking.status").value("ACTIVE"));
  }

  @Test
  void checkInBooking_returns404WhenNotFound() throws Exception {
    when(bookingService.checkInBooking(999L))
        .thenThrow(new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt chỗ"));

    mockMvc.perform(post("/api/bookings/999/checkin"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Không tìm thấy đơn đặt chỗ"));
  }

  @Test
  void checkInBooking_returns409OnConflict() throws Exception {
    when(bookingService.checkInBooking(2L))
        .thenThrow(new ApiException(HttpStatus.CONFLICT, "Ngày hiện tại không nằm trong thời gian thuê của đơn"));

    mockMvc.perform(post("/api/bookings/2/checkin"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("Ngày hiện tại không nằm trong thời gian thuê của đơn"));
  }
}
