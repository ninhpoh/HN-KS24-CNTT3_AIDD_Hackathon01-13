package com.deskhub.dto;

import com.deskhub.model.ZoneType;

public record ZoneTypeReport(ZoneType zoneType, int bookingCount, int revenue) {}
