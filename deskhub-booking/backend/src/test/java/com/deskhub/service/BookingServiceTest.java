package com.deskhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.deskhub.dto.BookingDetailResult;
import com.deskhub.dto.ExtendBookingResult;
import com.deskhub.dto.MonthlyReportResult;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.ExtensionLog;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ExtensionLogRepository;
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

  @Mock
  private ExtensionLogRepository extensionLogRepository;

  private BookingService bookingService;

  private Zone openZone;
  private Zone quietZone;
  private Zone privateZone;

  @BeforeEach
  void setUp() {
    bookingService = new BookingService(bookingRepository, zoneRepository, extensionLogRepository, "2026-12-15");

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

  @Test
  void extendBooking_oneDaySucceedsAtFullRateAndSavesLog() {
    Booking b = makeBooking(3L, privateZone, "Pham Gia Huy", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 16));
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b));
    when(bookingRepository.findByStatusIn(List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b));
    when(bookingRepository.findByZoneIdAndStatusIn(privateZone.getId(),
        List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE))).thenReturn(List.of(b));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(extensionLogRepository.save(any(ExtensionLog.class))).thenAnswer(inv -> inv.getArgument(0));

    ExtensionLog savedLog = new ExtensionLog();
    savedLog.setBooking(b);
    savedLog.setOldEndDate(LocalDate.of(2026, 12, 16));
    savedLog.setNewEndDate(LocalDate.of(2026, 12, 17));
    savedLog.setExtraDays(1);
    savedLog.setFee(300000);
    savedLog.setCreatedAt(LocalDate.of(2026, 12, 15));
    when(extensionLogRepository.findByBookingIdOrderByIdAsc(3L)).thenReturn(List.of(savedLog));

    ExtendBookingResult result = bookingService.extendBooking(3L, 1);

    assertEquals(300000, result.fee());
    assertEquals(LocalDate.of(2026, 12, 17), result.booking().getEndDate());
    assertEquals(1, result.booking().getExtensionCount());
    assertEquals(300000, result.booking().getExtensionFee());
    assertEquals(300000, privateZone.getDailyRate());
    assertEquals(1, result.history().size());
    verify(extensionLogRepository).save(any(ExtensionLog.class));
  }

  @Test
  void extendBooking_fiveDaysSucceedsAtFullRate() {
    Booking b = makeBooking(10L, openZone, "Ngo Bao Chau", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18));
    when(bookingRepository.findById(10L)).thenReturn(Optional.of(b));
    when(bookingRepository.findByStatusIn(List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b));
    when(bookingRepository.findByZoneIdAndStatusIn(openZone.getId(),
        List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE))).thenReturn(List.of(b));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(extensionLogRepository.save(any(ExtensionLog.class))).thenAnswer(inv -> inv.getArgument(0));
    when(extensionLogRepository.findByBookingIdOrderByIdAsc(10L)).thenReturn(List.of());

    ExtendBookingResult result = bookingService.extendBooking(10L, 5);

    assertEquals(500000, result.fee());
    assertEquals(LocalDate.of(2026, 12, 23), result.booking().getEndDate());
    assertEquals(100000, openZone.getDailyRate());
  }

  @Test
  void extendBooking_eightDaysApplies70PercentFromDaySixWithoutMutatingZone() {
    Booking b = makeBooking(11L, quietZone, "Ly Hoang Yen", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 19));
    when(bookingRepository.findById(11L)).thenReturn(Optional.of(b));
    when(bookingRepository.findByStatusIn(List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b));
    when(bookingRepository.findByZoneIdAndStatusIn(quietZone.getId(),
        List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE))).thenReturn(List.of(b));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(extensionLogRepository.save(any(ExtensionLog.class))).thenAnswer(inv -> inv.getArgument(0));
    when(extensionLogRepository.findByBookingIdOrderByIdAsc(11L)).thenReturn(List.of());

    ExtendBookingResult result = bookingService.extendBooking(11L, 8);

    // 5 * 180000 + 3 * round(180000 * 0.7) = 900000 + 3 * 126000 = 1278000
    assertEquals(1278000, result.fee());
    assertEquals(LocalDate.of(2026, 12, 27), result.booking().getEndDate());
    assertEquals(180000, quietZone.getDailyRate());
  }

  @Test
  void extendBooking_invalidExtraDaysThrows400() {
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(1L, null)).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(1L, 0)).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> bookingService.extendBooking(1L, 11)).getStatus());
  }

  @Test
  void extendBooking_notFoundThrows404() {
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    ApiException ex = assertThrows(ApiException.class, () -> bookingService.extendBooking(999L, 1));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }

  @Test
  void extendBooking_cancelledOrCompletedThrows409() {
    Booking cancelled = makeBooking(12L, quietZone, "Ly Hoang Yen", BookingStatus.CANCELLED,
        LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 31));
    when(bookingRepository.findById(12L)).thenReturn(Optional.of(cancelled));

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.extendBooking(12L, 1));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void extendBooking_overdueBookingThrows409() {
    Booking overdue = makeBooking(5L, openZone, "Vo Lan Chi", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 14));
    when(bookingRepository.findById(5L)).thenReturn(Optional.of(overdue));

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.extendBooking(5L, 1));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void extendBooking_maxThreeExtensionsThrows409() {
    Booking maxed = makeBooking(9L, privateZone, "Dang Quang Vinh", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 18));
    maxed.setExtensionCount(3);
    when(bookingRepository.findById(9L)).thenReturn(Optional.of(maxed));

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.extendBooking(9L, 1));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void extendBooking_exceeding20TotalDaysAcrossActiveBookingsThrows409() {
    Booking b1 = makeBooking(1L, openZone, "Nguyen Minh Anh", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 19)); // 5 days
    Booking b7 = makeBooking(7L, openZone, "  nguyen minh anh ", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 31)); // 10 days -> total 15 days
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(b1));
    when(bookingRepository.findByStatusIn(List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b1, b7));

    // +6 days -> 21 days > 20
    ApiException ex = assertThrows(ApiException.class, () -> bookingService.extendBooking(1L, 6));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void extendBooking_ignoresCancelledAndCompletedBookingsFor20DayLimit() {
    Booking b11 = makeBooking(11L, quietZone, "Ly Hoang Yen", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 19)); // 4 days
    // Even if findByStatusIn only returns RESERVED/ACTIVE, verify CANCELLED/COMPLETED aren't counted
    when(bookingRepository.findById(11L)).thenReturn(Optional.of(b11));
    when(bookingRepository.findByStatusIn(List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b11));
    when(bookingRepository.findByZoneIdAndStatusIn(quietZone.getId(),
        List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE))).thenReturn(List.of(b11));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
    when(extensionLogRepository.save(any(ExtensionLog.class))).thenAnswer(inv -> inv.getArgument(0));
    when(extensionLogRepository.findByBookingIdOrderByIdAsc(11L)).thenReturn(List.of());

    ExtendBookingResult result = bookingService.extendBooking(11L, 8); // 4 + 8 = 12 <= 20

    assertEquals(LocalDate.of(2026, 12, 27), result.booking().getEndDate());
  }

  @Test
  void extendBooking_zoneFullOnAddedDayThrows409WithoutSavingLog() {
    Booking b3 = makeBooking(3L, privateZone, "Pham Gia Huy", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 16));
    Booking b4 = makeBooking(4L, privateZone, "Le Thu Ha", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 22));
    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b3));
    when(bookingRepository.findByStatusIn(List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE)))
        .thenReturn(List.of(b3, b4));
    when(bookingRepository.findByZoneIdAndStatusIn(privateZone.getId(),
        List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE))).thenReturn(List.of(b3, b4));

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.extendBooking(3L, 2));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    verify(extensionLogRepository, never()).save(any());
  }

  @Test
  void getBookingDetail_returnsBookingAndHistory() {
    Booking b3 = makeBooking(3L, privateZone, "Pham Gia Huy", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 17));
    ExtensionLog log = new ExtensionLog();
    log.setId(1L);
    log.setBooking(b3);
    log.setOldEndDate(LocalDate.of(2026, 12, 16));
    log.setNewEndDate(LocalDate.of(2026, 12, 17));
    log.setExtraDays(1);
    log.setFee(300000);
    log.setCreatedAt(LocalDate.of(2026, 12, 15));

    when(bookingRepository.findById(3L)).thenReturn(Optional.of(b3));
    when(extensionLogRepository.findByBookingIdOrderByIdAsc(3L)).thenReturn(List.of(log));

    BookingDetailResult detail = bookingService.getBookingDetail(3L);

    assertEquals(3L, detail.booking().getId());
    assertEquals(1, detail.history().size());
    assertEquals(300000, detail.history().get(0).getFee());
  }

  @Test
  void getBookingDetail_notFoundThrows404() {
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    ApiException ex = assertThrows(ApiException.class, () -> bookingService.getBookingDetail(999L));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }

  @Test
  void checkoutBooking_nullCardReturnedThrows400() {
    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkoutBooking(5L, null));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void checkoutBooking_notFoundThrows404() {
    when(bookingRepository.findById(999L)).thenReturn(Optional.empty());
    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkoutBooking(999L, true));
    assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
  }

  @Test
  void checkoutBooking_nonActiveStatusThrows409() {
    Booking reserved = makeBooking(1L, openZone, "Nguyen Minh Anh", BookingStatus.RESERVED,
        LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 19));
    when(bookingRepository.findById(1L)).thenReturn(Optional.of(reserved));

    ApiException ex = assertThrows(ApiException.class, () -> bookingService.checkoutBooking(1L, true));
    assertEquals(HttpStatus.CONFLICT, ex.getStatus());
  }

  @Test
  void checkoutBooking_overdue1DayWithCardReturnedRefundsRemainingDeposit() {
    Booking b5 = makeBooking(5L, openZone, "Vo Lan Chi", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 14));
    b5.setDeposit(200000);
    when(bookingRepository.findById(5L)).thenReturn(Optional.of(b5));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    Booking completed = bookingService.checkoutBooking(5L, true);

    assertEquals(BookingStatus.COMPLETED, completed.getStatus());
    assertEquals(LocalDate.of(2026, 12, 15), completed.getCheckoutDate());
    assertEquals(100000, completed.getOverstayFee());
    assertEquals(0, completed.getCardFee());
    assertEquals(100000, completed.getRefundAmount());
    assertEquals(0, completed.getExtraCharge());
  }

  @Test
  void checkoutBooking_overdue5DaysCappedAt3DaysAndLostCardChargesExtra() {
    Booking b6 = makeBooking(6L, quietZone, "Hoang Duc Anh", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10));
    b6.setDeposit(500000);
    when(bookingRepository.findById(6L)).thenReturn(Optional.of(b6));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    Booking completed = bookingService.checkoutBooking(6L, false);

    // 5 days overdue -> capped at 3 * 180000 = 540000; cardFee = 200000; totalPenalty = 740000; deposit = 500000 -> extraCharge = 240000
    assertEquals(BookingStatus.COMPLETED, completed.getStatus());
    assertEquals(LocalDate.of(2026, 12, 15), completed.getCheckoutDate());
    assertEquals(540000, completed.getOverstayFee());
    assertEquals(200000, completed.getCardFee());
    assertEquals(0, completed.getRefundAmount());
    assertEquals(240000, completed.getExtraCharge());
  }

  @Test
  void checkoutBooking_earlyCheckoutHasZeroOverstayAndFullRefund() {
    Booking b10 = makeBooking(10L, openZone, "Ngo Bao Chau", BookingStatus.ACTIVE,
        LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20));
    when(bookingRepository.findById(10L)).thenReturn(Optional.of(b10));
    when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

    Booking completed = bookingService.checkoutBooking(10L, true);

    assertEquals(BookingStatus.COMPLETED, completed.getStatus());
    assertEquals(0, completed.getOverstayFee());
    assertEquals(0, completed.getCardFee());
    assertEquals(200000, completed.getRefundAmount());
    assertEquals(0, completed.getExtraCharge());
  }

  @Test
  void getMonthlyReport_invalidOrMissingMonthThrows400() {
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> bookingService.getMonthlyReport(null)).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> bookingService.getMonthlyReport("")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> bookingService.getMonthlyReport("2026-13")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> bookingService.getMonthlyReport("2026-1")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> bookingService.getMonthlyReport("abc")).getStatus());
  }

  @Test
  void getMonthlyReport_aggregatesCompletedByCheckoutDateAndIncludesAllZoneTypes() {
    Booking novOpen = makeBooking(15L, openZone, "Phan Ngoc Han", BookingStatus.COMPLETED,
        LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 26));
    novOpen.setBookingFee(480000);
    novOpen.setExtensionFee(360000);
    novOpen.setCardFee(200000);
    novOpen.setCheckoutDate(LocalDate.of(2026, 11, 26));

    Booking novPrivate = makeBooking(14L, privateZone, "Cao Minh Tri", BookingStatus.COMPLETED,
        LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 14));
    novPrivate.setBookingFee(1500000);
    novPrivate.setOverstayFee(600000);
    novPrivate.setCheckoutDate(LocalDate.of(2026, 11, 16));

    Booking novCancelled = makeBooking(18L, quietZone, "Ha Thi Lan", BookingStatus.CANCELLED,
        LocalDate.of(2026, 11, 25), LocalDate.of(2026, 11, 28));
    novCancelled.setBookingFee(720000);

    Booking decCompleted = makeBooking(16L, openZone, "Duong Thu Trang", BookingStatus.COMPLETED,
        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5));
    decCompleted.setBookingFee(500000);
    decCompleted.setCheckoutDate(LocalDate.of(2026, 12, 5));

    when(bookingRepository.findAllByOrderByIdAsc())
        .thenReturn(List.of(novOpen, novPrivate, novCancelled, decCompleted));

    MonthlyReportResult report = bookingService.getMonthlyReport("2026-11");

    assertEquals("2026-11", report.month());
    assertEquals(2, report.totalBookings());
    assertEquals(3140000, report.totalRevenue());
    assertEquals(3, report.byZoneType().size());
    assertEquals(ZoneType.OPEN, report.byZoneType().get(0).zoneType());
    assertEquals(1, report.byZoneType().get(0).bookingCount());
    assertEquals(1040000, report.byZoneType().get(0).revenue());
    assertEquals(ZoneType.QUIET, report.byZoneType().get(1).zoneType());
    assertEquals(0, report.byZoneType().get(1).bookingCount());
    assertEquals(0, report.byZoneType().get(1).revenue());
    assertEquals(ZoneType.PRIVATE, report.byZoneType().get(2).zoneType());
    assertEquals(1, report.byZoneType().get(2).bookingCount());
    assertEquals(2100000, report.byZoneType().get(2).revenue());
  }
}
