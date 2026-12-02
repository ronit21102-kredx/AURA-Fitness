package com.aurafitness.dto;

import com.aurafitness.model.PaymentStatus;
import jakarta.validation.constraints.NotNull;

public record UpdatePaymentStatusRequest(@NotNull PaymentStatus paymentStatus) {}
