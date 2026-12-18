package com.deskhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

  @Mock
  private BookingRepository bookingRepository;

  @Mock
  private ZoneRepository zoneRepository;

  private BookingService bookingService;

  private Zone openZone;
  private Zone quietZone;
  private Zone privateZone;

  @BeforeEach
  void setUp() {
    bookingService = new BookingService(bookingRepository, zoneRepository, "2026-12-15");

    openZone = new Zone();
    openZone.setId(1L);
    openZone.setName("Open Space A");
    openZone.setZoneType(ZoneType.OPEN);
    openZone.setSeatCount(10);
    openZone.setDailyRate(100000);
    openZone.setDeposit(200000);

    quietZone = new Zone();
    quietZone.setId(2L);
    quietZone.setName("Quiet Zone B");
    quietZone.setZoneType(ZoneType.QUIET);
    quietZone.setSeatCount(5);
    quietZone.setDailyRate(180000);
    quietZone.setDeposit(300000);

    privateZone = new Zone();
    privateZone.setId(3L);
    privateZone.setName("Private Booth 1");
    privateZone.setZoneType(ZoneType.PRIVATE);
    privateZone.setSeatCount(1);
    privateZone.setDailyRate(300000);
    privateZone.setDeposit(500000);
  }

  private Booking makeBooking(Long id, Zone zone, String customerName, BookingStatus status,
      LocalDate startDate, LocalDate endDate) {
    Booking b = new Booking();
    b.setId(id);
    b.setZone(zone);
    b.setCustomerName(customerName);
    b.setStatus(status);
    b.setStartDate(startDate);
    b.setEndDate(endDate);
    b.setBookingFee(100000);
    b.setDeposit(zone.getDeposit());
    return b;
  }

  @Test
  void listBookings_trimsAndIgnoresCaseForKeyword() {
    Booking b1 = makeBooking(8L, openZone, "Bui Thanh Mai", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16));
    Booking b2 = makeBooking(9L, quietZone, "Nguyen Van An", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18));
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b2));

    List<Booking> result = bookingService.listBookings(null, null, "  bui  ");

    assertEquals(1, result.size());
    assertEquals(8L, result.get(0).getId());
  }

  @Test
  void listBookings_blankKeywordReturnsAll() {
    Booking b1 = makeBooking(1L, openZone, "Bui Thanh Mai", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16));
    Booking b2 = makeBooking(2L, quietZone, "Nguyen Van An", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18));
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b2));

    List<Booking> result = bookingService.listBookings(null, null, "   ");

    assertEquals(2, result.size());
  }

  @Test
  void listBookings_filtersByZoneTypeCombinedWithStatusAndKeyword() {
    Booking b1 = makeBooking(1L, openZone, "Bui Thanh Mai", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16));
    Booking b2 = makeBooking(2L, privateZone, "Bui Thanh Mai", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18));
    Booking b3 = makeBooking(3L, privateZone, "Bui Thanh Mai", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 19));
    when(bookingRepository.findAllByOrderByIdAsc()).thenReturn(List.of(b1, b2, b3));

    List<Booking> result = bookingService.listBookings("RESERVED", "PRIVATE", "bui");

    assertEquals(1, result.size());
    assertEquals(3L, result.get(0).getId());
  }

  @Test
  void listBookings_invalidZoneTypeThrows400() {
    ApiException ex = assertThrows(ApiException.class,
        () -> bookingService.listBookings(null, "VIP", null));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void listBookings_invalidStatusThrows400() {
    ApiException ex = assertThrows(ApiException.class,
        () -> bookingService.listBookings("INVALID", null, null));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void checkInBooking_succeedsForReservedWithinPeriod() {
    Booking b = makeBooking(1L, openZone, "Nguyen Minh Anh", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 19));
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(b));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    Booking updated = bookingService.checkInBooking(1L);

    assertEquals(BookingStatus.ACTIVE, updated.getStatus());
    verify(bookingRepository).save(b);
  }

  @Test
  void checkInBooking_notFoundThrows404() {
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkInBooking(999L));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }

  @Test
  void checkInBooking_nonReservedStatusThrows409() {
    Booking b = makeBooking(3L, privateZone, "Pham Gia Huy", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 16));
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b));

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkInBooking(3L));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void checkInBooking_beforeStartDateThrows409() {
    Booking b = makeBooking(2L, openZone, "Tran Quoc Bao", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 17), LocalDate.of(2026, 12, 20));
    when(bookingRepository.findById(2L)).thenReturn(Optional.of(b));

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkInBooking(2L));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void checkInBooking_afterEndDateThrows409() {
    Booking b = makeBooking(10L, openZone, "Le Van Cuong", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 14));
    when(bookingRepository.findById(10L)).thenReturn(Optional.of(b));

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkInBooking(10L));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }
}
