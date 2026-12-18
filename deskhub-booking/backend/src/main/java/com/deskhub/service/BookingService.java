package com.deskhub.service;

import com.deskhub.dto.BookingDetailResult;
import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.dto.ExtendBookingResult;
import com.deskhub.dto.MonthlyReportResult;
import com.deskhub.dto.ZoneTypeReport;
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
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_BOOKING_DAYS = 14;
  public static final int MAX_EXTENSION_DAYS = 10;
  public static final int MAX_EXTENSION_COUNT = 3;
  public static final int MAX_CUSTOMER_HELD_DAYS = 20;
  private static final int FULL_RATE_EXTENSION_DAYS = 5;
  private static final double DISCOUNTED_RATE_MULTIPLIER = 0.7;
  private static final int MAX_OVERSTAY_CHARGE_DAYS = 3;
  private static final int LOST_CARD_FEE = 200000;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE);

  private final BookingRepository bookingRepository;
  private final ZoneRepository zoneRepository;
  private final ExtensionLogRepository extensionLogRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      ZoneRepository zoneRepository,
      ExtensionLogRepository extensionLogRepository,
      @Value("${deskhub.today:2026-12-15}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.zoneRepository = zoneRepository;
    this.extensionLogRepository = extensionLogRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Number of days of a period, counting both the first and the last day. */
  public static int lengthOf(LocalDate startDate, LocalDate endDate) {
    return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
  }

  public List<Zone> listZones() {
    return zoneRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String zoneTypeFilter, String keyword) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.trim().isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter.trim());
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Trạng thái lọc không hợp lệ");
      }
    }

    ZoneType zoneType = null;
    if (zoneTypeFilter != null && !zoneTypeFilter.trim().isEmpty()) {
      try {
        zoneType = ZoneType.valueOf(zoneTypeFilter.trim());
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Loại khu không hợp lệ");
      }
    }

    String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
    final BookingStatus targetStatus = status;
    final ZoneType targetZoneType = zoneType;

    return bookingRepository.findAllByOrderByIdAsc().stream()
        .filter(b -> targetStatus == null || b.getStatus() == targetStatus)
        .filter(b -> targetZoneType == null || (b.getZone() != null && b.getZone().getZoneType() == targetZoneType))
        .filter(b -> normalizedKeyword.isEmpty()
            || b.getCustomerName().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
        .toList();
  }

  /** True when on at least one day of the period every seat of the zone is held by another booking. */
  private boolean isZoneFull(Zone zone, LocalDate start, LocalDate end, Long excludeBookingId) {
    List<Booking> holding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES);
    for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
      final LocalDate current = day;
      long used = holding.stream()
          .filter(other -> excludeBookingId == null || !excludeBookingId.equals(other.getId()))
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (used >= zone.getSeatCount()) {
        return true;
      }
    }
    return false;
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getZoneId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "zoneId is required");
    }
    Zone zone = zoneRepository.findById(request.getZoneId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zone not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    int days = lengthOf(startDate, endDate);
    if (days > MAX_BOOKING_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 days");
    }
    if (isZoneFull(zone, startDate, endDate, null)) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one day of this period");
    }

    Booking booking = new Booking();
    booking.setZone(zone);
    booking.setCustomerName(request.getCustomerName().trim());
    booking.setStartDate(startDate);
    booking.setEndDate(endDate);
    booking.setBookingFee(days * zone.getDailyRate());
    booking.setDeposit(zone.getDeposit());
    booking.setStatus(BookingStatus.RESERVED);
    return bookingRepository.save(booking);
  }

  public Booking checkInBooking(Long bookingId) {
    Booking booking = bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt chỗ"));

    if (booking.getStatus() != BookingStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Chỉ đơn ở trạng thái Đã đặt mới được check-in");
    }

    LocalDate today = getToday();
    if (today.isBefore(booking.getStartDate()) || today.isAfter(booking.getEndDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Ngày hiện tại không nằm trong thời gian thuê của đơn");
    }

    booking.setStatus(BookingStatus.ACTIVE);
    return bookingRepository.save(booking);
  }

  public BookingDetailResult getBookingDetail(Long bookingId) {
    Booking booking = bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt chỗ"));
    List<ExtensionLog> history = extensionLogRepository.findByBookingIdOrderByIdAsc(bookingId);
    return new BookingDetailResult(booking, history);
  }

  @Transactional
  public ExtendBookingResult extendBooking(Long bookingId, Integer extraDays) {
    if (extraDays == null || extraDays < 1 || extraDays > MAX_EXTENSION_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Số ngày gia hạn phải là số nguyên từ 1 đến 10");
    }

    Booking booking = bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt chỗ"));

    if (!ACTIVE_STATUSES.contains(booking.getStatus())) {
      throw new ApiException(HttpStatus.CONFLICT, "Chỉ đơn ở trạng thái Đã đặt hoặc Đang ngồi mới được gia hạn");
    }

    LocalDate today = getToday();
    LocalDate oldEndDate = booking.getEndDate();
    if (oldEndDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Đơn đã quá hạn kết thúc, vui lòng trả chỗ thay vì gia hạn");
    }

    if (booking.getExtensionCount() >= MAX_EXTENSION_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Đơn đã đạt tối đa 3 lần gia hạn");
    }

    LocalDate newEndDate = oldEndDate.plusDays(extraDays);

    String normalizedCustomer = booking.getCustomerName().trim().toLowerCase(Locale.ROOT);
    int otherHeldDays = bookingRepository.findByStatusIn(ACTIVE_STATUSES).stream()
        .filter(other -> !other.getId().equals(booking.getId()))
        .filter(other -> other.getCustomerName().trim().toLowerCase(Locale.ROOT).equals(normalizedCustomer))
        .mapToInt(other -> lengthOf(other.getStartDate(), other.getEndDate()))
        .sum();
    int totalHeldDays = otherHeldDays + lengthOf(booking.getStartDate(), newEndDate);
    if (totalHeldDays > MAX_CUSTOMER_HELD_DAYS) {
      throw new ApiException(HttpStatus.CONFLICT, "Tổng số ngày thuê của khách hàng không được vượt quá 20 ngày");
    }

    if (isZoneFull(booking.getZone(), oldEndDate.plusDays(1), newEndDate, booking.getId())) {
      throw new ApiException(HttpStatus.CONFLICT, "Khu vực đã hết chỗ trong một hoặc nhiều ngày được gia hạn");
    }

    int dailyRate = booking.getZone().getDailyRate();
    int fullRateDays = Math.min(extraDays, FULL_RATE_EXTENSION_DAYS);
    int discountedDays = Math.max(0, extraDays - FULL_RATE_EXTENSION_DAYS);
    int discountedDailyRate = (int) Math.round(dailyRate * DISCOUNTED_RATE_MULTIPLIER);
    int fee = fullRateDays * dailyRate + discountedDays * discountedDailyRate;

    booking.setEndDate(newEndDate);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee(booking.getExtensionFee() + fee);
    Booking savedBooking = bookingRepository.save(booking);

    ExtensionLog log = new ExtensionLog();
    log.setBooking(savedBooking);
    log.setOldEndDate(oldEndDate);
    log.setNewEndDate(newEndDate);
    log.setExtraDays(extraDays);
    log.setFee(fee);
    log.setCreatedAt(today);
    extensionLogRepository.save(log);

    List<ExtensionLog> history = extensionLogRepository.findByBookingIdOrderByIdAsc(savedBooking.getId());
    return new ExtendBookingResult(savedBooking, fee, history);
  }

  @Transactional
  public Booking checkoutBooking(Long bookingId, Boolean cardReturned) {
    if (cardReturned == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Vui lòng chọn trạng thái trả thẻ (cardReturned)");
    }

    Booking booking = bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt chỗ"));

    if (booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Chỉ đơn ở trạng thái Đang ngồi mới được trả chỗ");
    }

    LocalDate today = getToday();
    int overstayDays = Math.max(0, (int) ChronoUnit.DAYS.between(booking.getEndDate(), today));
    int chargeableDays = Math.min(overstayDays, MAX_OVERSTAY_CHARGE_DAYS);
    int overstayFee = chargeableDays * booking.getZone().getDailyRate();
    int cardFee = cardReturned ? 0 : LOST_CARD_FEE;

    int totalPenalty = overstayFee + cardFee;
    int deposit = booking.getDeposit();
    int refundAmount = Math.max(0, deposit - totalPenalty);
    int extraCharge = Math.max(0, totalPenalty - deposit);

    booking.setOverstayFee(overstayFee);
    booking.setCardFee(cardFee);
    booking.setRefundAmount(refundAmount);
    booking.setExtraCharge(extraCharge);
    booking.setStatus(BookingStatus.COMPLETED);
    booking.setCheckoutDate(today);
    return bookingRepository.save(booking);
  }

  public MonthlyReportResult getMonthlyReport(String month) {
    if (month == null || !month.trim().matches("^\\d{4}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Tháng báo cáo phải có định dạng YYYY-MM hợp lệ");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(month.trim());
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Tháng báo cáo phải có định dạng YYYY-MM hợp lệ");
    }

    Map<ZoneType, Integer> counts = new EnumMap<>(ZoneType.class);
    Map<ZoneType, Integer> revenues = new EnumMap<>(ZoneType.class);
    for (ZoneType type : ZoneType.values()) {
      counts.put(type, 0);
      revenues.put(type, 0);
    }

    List<Booking> completedInMonth = bookingRepository.findAllByOrderByIdAsc().stream()
        .filter(b -> b.getStatus() == BookingStatus.COMPLETED && b.getCheckoutDate() != null)
        .filter(b -> YearMonth.from(b.getCheckoutDate()).equals(targetMonth))
        .toList();

    for (Booking b : completedInMonth) {
      ZoneType type = b.getZone().getZoneType();
      int bookingRevenue = b.getBookingFee() + b.getExtensionFee() + b.getOverstayFee() + b.getCardFee();
      counts.put(type, counts.get(type) + 1);
      revenues.put(type, revenues.get(type) + bookingRevenue);
    }

    List<ZoneTypeReport> byZoneType = new ArrayList<>();
    int totalBookings = 0;
    int totalRevenue = 0;
    for (ZoneType type : ZoneType.values()) {
      int count = counts.get(type);
      int rev = revenues.get(type);
      byZoneType.add(new ZoneTypeReport(type, count, rev));
      totalBookings += count;
      totalRevenue += rev;
    }

    return new MonthlyReportResult(targetMonth.toString(), totalBookings, totalRevenue, byZoneType);
  }
}
