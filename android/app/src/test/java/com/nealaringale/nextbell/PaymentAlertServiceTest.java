package com.nealaringale.nextbell;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PaymentAlertServiceTest {
    @Test
    public void legacySmsConsentNeverEnablesNotificationTracking() {
        assertFalse(PaymentAlertService.isCurrentConsentEnabled(false, true));
        assertFalse(PaymentAlertService.isCurrentConsentEnabled(false, false));
    }

    @Test
    public void currentNotificationConsentControlsTracking() {
        assertTrue(PaymentAlertService.isCurrentConsentEnabled(true, true));
        assertFalse(PaymentAlertService.isCurrentConsentEnabled(true, false));
    }

    @Test
    public void rejectsEmptyOrOversizedNotificationPayloads() {
        assertFalse(PaymentAlertService.isSafePayload(null, null));
        assertFalse(PaymentAlertService.isSafePayload("  ", ""));
        assertFalse(PaymentAlertService.isSafePayload("A".repeat(2_001), "₹200"));
        assertFalse(PaymentAlertService.isSafePayload("Bank alert", "B".repeat(2_001)));
    }

    @Test
    public void acceptsBoundedReadableNotificationPayloads() {
        assertTrue(PaymentAlertService.isSafePayload("Payment", "₹350 paid"));
        assertTrue(PaymentAlertService.isSafePayload(null, "₹350 paid"));
        assertTrue(PaymentAlertService.isSafePayload("Bank alert", null));
        assertTrue(PaymentAlertService.isSafePayload("A".repeat(2_000), "₹1"));
    }

    @Test
    public void boundsAndNormalizesDiagnosticPackageNames() {
        assertEquals("com.phonepe.app", PaymentAlertService.safePackageName("com.phonepe.app"));
        assertEquals("", PaymentAlertService.safePackageName(null));
        assertEquals("", PaymentAlertService.safePackageName("p".repeat(201)));
    }
}
