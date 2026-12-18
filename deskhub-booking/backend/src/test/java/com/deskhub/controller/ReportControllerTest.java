package com.deskhub.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deskhub.dto.MonthlyReportResult;
import com.deskhub.dto.ZoneTypeReport;
import com.deskhub.exception.ApiException;
import com.deskhub.model.ZoneType;
import com.deskhub.service.BookingService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReportController.class)
class ReportControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @MockBean
  private BookingService bookingService;

  @Test
  void getMonthlyReport_returns200WithAllZoneTypes() throws Exception {
    MonthlyReportResult result = new MonthlyReportResult(
        "2026-11",
        4,
        4190000,
        List.of(
            new ZoneTypeReport(ZoneType.OPEN, 2, 1340000),
            new ZoneTypeReport(ZoneType.QUIET, 1, 750000),
            new ZoneTypeReport(ZoneType.PRIVATE, 1, 2100000)));
    when(bookingService.getMonthlyReport("2026-11")).thenReturn(result);

    mockMvc.perform(get("/api/reports/monthly").param("month", "2026-11"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.month").value("2026-11"))
        .andExpect(jsonPath("$.totalBookings").value(4))
        .andExpect(jsonPath("$.totalRevenue").value(4190000))
        .andExpect(jsonPath("$.byZoneType.length()").value(3));
  }

  @Test
  void getMonthlyReport_returns400OnInvalidOrMissingMonth() throws Exception {
    when(bookingService.getMonthlyReport(null))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Tháng báo cáo phải có định dạng YYYY-MM hợp lệ"));
    when(bookingService.getMonthlyReport("2026-13"))
        .thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Tháng báo cáo phải có định dạng YYYY-MM hợp lệ"));

    mockMvc.perform(get("/api/reports/monthly"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Tháng báo cáo phải có định dạng YYYY-MM hợp lệ"));

    mockMvc.perform(get("/api/reports/monthly").param("month", "2026-13"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("Tháng báo cáo phải có định dạng YYYY-MM hợp lệ"));
  }
}
