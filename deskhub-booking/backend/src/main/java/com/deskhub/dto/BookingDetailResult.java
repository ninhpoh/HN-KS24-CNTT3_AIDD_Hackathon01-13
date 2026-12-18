package com.deskhub.dto;

import com.deskhub.model.Booking;
import com.deskhub.model.ExtensionLog;
import java.util.List;

public record BookingDetailResult(Booking booking, List<ExtensionLog> history) {}
