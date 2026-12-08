package com.nealaringale.nextbell;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TransactionNotificationAccessTest {
    @Test
    public void acceptsExplicitlySupportedPaymentApps() {
        assertTrue(TransactionNotificationAccess.isSupportedPackage("com.phonepe.app"));
        assertTrue(TransactionNotificationAccess.isSupportedPackage("net.one97.paytm"));
        assertTrue(TransactionNotificationAccess.isSupportedPackage("com.google.android.apps.nbu.paisa.user"));
        assertTrue(TransactionNotificationAccess.isSupportedPackage("com.csam.icici.bank.imobile"));
    }

    @Test
    public void rejectsUnlistedAndGenericMessagingApps() {
        assertFalse(TransactionNotificationAccess.isSupportedPackage("com.whatsapp"));
        assertFalse(TransactionNotificationAccess.isSupportedPackage("com.google.android.apps.messaging"));
        assertFalse(TransactionNotificationAccess.isSupportedPackage("com.example.bank.fake"));
        assertFalse(TransactionNotificationAccess.isSupportedPackage(null));
        assertFalse(TransactionNotificationAccess.isSupportedPackage("  "));
    }

    @Test
    public void requiresFinancialEvidenceInNotificationPreview() {
        assertTrue(TransactionNotificationAccess.isLikelyFinancialNotification(
                "com.phonepe.app", "Payment successful", "Paid ₹350 to Cafe"));
        assertFalse(TransactionNotificationAccess.isLikelyFinancialNotification(
                "com.phonepe.app", "Hello", "Your order is ready"));
        assertFalse(TransactionNotificationAccess.isLikelyFinancialNotification(
                "com.phonepe.app", "", " "));
        assertTrue(TransactionNotificationAccess.isLikelyFinancialNotification(
                "com.csam.icici.bank.imobile", "ICICI Bank", "- Rs1.00"));
        assertFalse(TransactionNotificationAccess.isLikelyFinancialNotification(
                "com.whatsapp", "ICICI Bank", "- Rs1.00"));
        assertFalse(TransactionNotificationAccess.isLikelyFinancialNotification(
                "com.whatsapp", "Bank transaction", "Your account was debited ₹500"));
        assertFalse(TransactionNotificationAccess.isLikelyFinancialNotification(
                "com.example.bank.fake", "Payment", "₹500 paid successfully"));
    }
}
