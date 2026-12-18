package com.deskhub.dto;

import java.util.List;

public record MonthlyReportResult(String month, int totalBookings, int totalRevenue, List<ZoneTypeReport> byZoneType) {}
