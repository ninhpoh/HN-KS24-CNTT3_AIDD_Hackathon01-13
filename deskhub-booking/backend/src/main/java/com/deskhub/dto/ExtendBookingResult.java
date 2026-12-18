package com.deskhub.dto;

import com.deskhub.model.Booking;
import com.deskhub.model.ExtensionLog;
import java.util.List;

public record ExtendBookingResult(Booking booking, int fee, List<ExtensionLog> history) {}
