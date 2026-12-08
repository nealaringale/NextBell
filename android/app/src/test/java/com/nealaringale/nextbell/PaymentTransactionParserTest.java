package com.nealaringale.nextbell;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;

import org.junit.Test;

public class PaymentTransactionParserTest {
    private static final LocalDate RECEIVED = LocalDate.of(2026, 11, 7);

    @Test
    public void parsesTransactionWhenNotificationTitleContainsAllDetails() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "ICICI Bank: A/c XX702 debited by Rs 75.00 at Cafe",
                "",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(7_500L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals("Cafe", parsed.merchant);
    }

    @Test
    public void parsesIciciBankDebitAlertWithNonStandardSenderAndPayee() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "AX-ICICIT-S",
                "ICICI Bank Acct XX702 debited for Rs 1.00 on 09-Nov-26; "
                        + "REKHA VDARAKANA credited. UPI:242765527003. Call 18002662 for dispute.",
                LocalDate.of(2026, 11, 9)
        );
        assertNotNull(parsed);
        assertEquals(100L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals(LocalDate.of(2026, 11, 9), parsed.date);
        assertEquals("REKHA VDARAKANA", parsed.merchant);
        assertEquals("UPI", parsed.paymentMode);
    }

    @Test
    public void parsesBankCreditAlertFromNonStandardSender() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "AX-ICICIT-S",
                "INR 2,000.00 credited to your account from REKHA VDARAKANA.",
                LocalDate.of(2026, 11, 9)
        );
        assertNotNull(parsed);
        assertEquals(200_000L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.CREDIT, parsed.direction);
        assertEquals("REKHA VDARAKANA", parsed.merchant);
    }

    @Test
    public void rejectsPersonalMessageEvenWhenMoneyIsMentioned() {
        assertNull(PaymentTransactionParser.parse(
                "MOM", "I paid Rs 100 for lunch; send me later.",
                LocalDate.of(2026, 11, 9)
        ));
    }

    @Test
    public void rejectsBankDebitFromAnUnlistedNotificationPackage() {
        assertNull(PaymentTransactionParser.parseNotification(
                "com.vendor.smsclient",
                "ICICI Bank",
                "Your A/c XX702 has been debited by INR 1,250.00 at Local Cafe.",
                RECEIVED
        ));
    }

    @Test
    public void rejectsGenericPaymentNotificationFromUnknownAppPackage() {
        assertNull(PaymentTransactionParser.parseNotification(
                "com.example.notification.wrapper",
                "Payment successful",
                "You paid Rs 89.00 to Cafe using UPI successfully.",
                RECEIVED
        ));
    }

    @Test
    public void parsesCardSpendNotificationWithSpentOnMerchantWording() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "Card transaction",
                "INR 456.75 spent on Amazon using your card.",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(45_675L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals("Amazon", parsed.merchant);
        assertEquals("Shopping", parsed.category);
    }

    @Test
    public void rejectsIncomingCreditFromUnknownNotificationSource() {
        assertNull(PaymentTransactionParser.parseNotification(
                "com.unknown.sms.wrapper",
                "Bank credit",
                "INR 2,000.00 credited to your account from Rahul.",
                RECEIVED
        ));
    }

    @Test
    public void rejectsUnrelatedPersonalPaidMessageFromUnknownApp() {
        assertNull(PaymentTransactionParser.parseNotification(
                "com.unknown.sms.wrapper",
                "Message from friend",
                "I paid Rs 100 for lunch today.",
                RECEIVED
        ));
    }

    @Test
    public void parsesSignedAmountPreviewFromSupportedBankApp() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "ICICI Bank",
                "- Rs1.00",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(100L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals("Unidentified merchant", parsed.merchant);
        assertEquals("Other", parsed.category);
    }

    @Test
    public void extractsMerchantFromSupportedBankAppFullUpiText() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "ICICI Bank",
                "ICICI Bank account debited by Rs 240.00 for UPI payment to Swiggy",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(24_000L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals("Swiggy", parsed.merchant);
        assertEquals("Food & Drinks", parsed.category);
    }

    @Test
    public void explainsNotificationWithoutVisibleAmountOrDirection() {
        assertEquals("Amount not present in the notification preview",
                PaymentTransactionParser.notificationFailureReason(
                        "com.csam.icici.bank.imobile", "ICICI Bank", "Bank alert received", RECEIVED
                ));
    }

    @Test
    public void ignoresOrdinaryPersonalMessagesFromGenericMessagingApp() {
        assertNull(PaymentTransactionParser.parseNotification(
                "com.google.android.apps.messaging",
                "A friend",
                "I paid Rs. 100 for lunch, I will tell you later",
                RECEIVED
        ));
    }

    @Test
    public void parsesSupportedBankAppIciciAlert() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "ICICI Bank",
                "ICICI Bank Acct XX702 debited for Rs 1.00.",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(100L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
    }

    @Test
    public void parsesPaymentNotificationFromSupportedBankApp() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "VM-HDFCBK",
                "A/c XX1234 debited by Rs 240.00 at Swiggy. Avl Bal INR 1,700.00",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(24_000L, parsed.amountPaise);
        assertEquals(170_000L, parsed.availableBalancePaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals("Swiggy", parsed.merchant);
        assertEquals("Food & Drinks", parsed.category);
    }

    @Test
    public void parsesPaymentAppNotificationAndRejectsUntrustedApps() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.phonepe.app",
                "PhonePe",
                "You paid Rs. 79.00 to Cafe successfully",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(7_900L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);

        assertNull(PaymentTransactionParser.parseNotification(
                "com.random.game", "Reward", "You paid Rs. 79.00 successfully", RECEIVED
        ));
    }

    @Test
    public void parsesIncomingCreditFromPaymentNotification() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "Bank credit alert",
                "You received INR 500.00 from Rahul",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(50_000L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.CREDIT, parsed.direction);
        assertEquals("Income & Refunds", parsed.category);
    }

    @Test
    public void parsesDebitMerchantDateAndAvailableBalance() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "VM-HDFCBK",
                "UPI INR 250.00 debited from a/c xx1234 at Swiggy on 06-11-2026. "
                        + "Available balance: INR 1,250.50",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(25_000L, parsed.amountPaise);
        assertEquals(125_050L, parsed.availableBalancePaise);
        assertEquals(LocalDate.of(2026, 11, 6), parsed.date);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals("Swiggy", parsed.merchant);
        assertEquals("Food & Drinks", parsed.category);
        assertEquals("UPI", parsed.paymentMode);
    }

    @Test
    public void classifiesRefundAsIncomeAndNeverAsSpend() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "AD-ICICIB", "Rs. 99.50 refund credited to your account from Zomato", RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(9_950L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.CREDIT, parsed.direction);
        assertEquals("Income & Refunds", parsed.category);
    }

    @Test
    public void ignoresFailuresAndOrdinaryMessages() {
        assertNull(PaymentTransactionParser.parse("VM-HDFCBK",
                "Your UPI payment of Rs 250 failed and was not debited", RECEIVED));
        assertNull(PaymentTransactionParser.parse("Friend",
                "I will pay you Rs 250 tomorrow", RECEIVED));
        assertNull(PaymentTransactionParser.parse("Neala",
                "UPI payment of Rs 250 debited at Zomato successfully", RECEIVED));
    }

    @Test
    public void parsesBankFormatWithoutCurrencyPrefixWhenAmountIsContextualized() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "VM-HDFCBK", "A/c XX123 debited by 1,250.00 at Canteen. Avl balance Rs 500", RECEIVED
        );
        assertNotNull(parsed);
        assertEquals(125_000L, parsed.amountPaise);
        assertEquals(50_000L, parsed.availableBalancePaise);
    }

    @Test
    public void debitWithCreditedToVpaRemainsDebitAndExtractsIndianDate() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "VM-HDFCBK",
                "UPI Rs 150.00 debited from A/c XX1234 on 09-Nov-26 "
                        + "and credited to VPA swiggy@icici. Avl Bal INR 4,500.00",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(15_000L, parsed.amountPaise);
        assertEquals(450_000L, parsed.availableBalancePaise);
        assertEquals(LocalDate.of(2026, 11, 9), parsed.date);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals("Swiggy", parsed.merchant);
        assertEquals("Food & Drinks", parsed.category);
    }

    @Test
    public void balanceBeforeDebitDoesNotBecomeTransactionAmount() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "VM-SBIINB",
                "Bal INR 5,000. Rs 200 debited at Cafe on 09-11-2026",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(20_000L, parsed.amountPaise);
        assertEquals(500_000L, parsed.availableBalancePaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
    }

    @Test
    public void creditedToOwnAccountIsStillRecognizedAsIncome() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "AD-ICICIB",
                "INR 500.00 credited to your account from Rahul",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(50_000L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.CREDIT, parsed.direction);
    }

    @Test
    public void fuzzyMerchantMatchAndStableFingerprintWork() {
        String body = "UPI payment of Rs 150 debited at flipkartt successfully";
        PaymentTransactionParser.ParsedTransaction first =
                PaymentTransactionParser.parse("VM-SBIINB", body, RECEIVED);
        PaymentTransactionParser.ParsedTransaction second =
                PaymentTransactionParser.parse("VM-SBIINB", body, RECEIVED);

        assertNotNull(first);
        assertEquals("Flipkart", first.merchant);
        assertEquals("Shopping", first.category);
        assertEquals(first.fingerprint, second.fingerprint);
    }

    @Test
    public void refundRemainsCreditWhenOriginalPurchaseIsMentionedLater() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "VM-ICICIB",
                "Refund of INR 499.00 for your earlier purchase has been credited to your account. "
                        + "Original purchase was debited on 01-Nov-2026.",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(49_900L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.CREDIT, parsed.direction);
        assertEquals("Income & Refunds", parsed.category);
    }

    @Test
    public void completedDebitSurvivesGenericFailureHelpTextInLaterSentence() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "VM-HDFCBK",
                "A/c XX702 debited by INR 250.00 at Cafe. "
                        + "If you did not make this transaction, contact the bank if it failed.",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(25_000L, parsed.amountPaise);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
    }

    @Test
    public void ambiguousSuccessfulTransferIsNotAssumedToBeDebit() {
        assertNull(PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "Bank transaction",
                "UPI transaction of INR 500.00 successful.",
                RECEIVED
        ));
    }

    @Test
    public void extractsBankReferenceAndAccountSuffixForStableIdentity() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "AX-ICICIT-S",
                "ICICI Bank A/c XX702 debited by Rs 150.00 at Swiggy. "
                        + "UPI Ref No 123456789012. Avl Bal INR 1,200.00",
                RECEIVED,
                1_794_000_000_000L
        );

        assertNotNull(parsed);
        assertEquals("123456789012", parsed.referenceId);
        assertEquals("702", parsed.accountSuffix);
        assertEquals(15_000L, parsed.amountPaise);
        assertEquals("UPI", parsed.paymentMode);
    }

    @Test
    public void bankAlertParserAndPaymentNotificationShareReferenceDespiteDifferentText() {
        long timestamp = 1_794_000_000_000L;
        PaymentTransactionParser.ParsedTransaction sms = PaymentTransactionParser.parse(
                "AX-ICICIT-S",
                "ICICI Bank A/c XX702 debited by Rs 240.00 at Swiggy on 27-Nov-2026. "
                        + "UPI Ref No 123456789012.",
                RECEIVED,
                timestamp
        );
        PaymentTransactionParser.ParsedTransaction notification = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "ICICI Bank",
                "A/c XX702 debited by INR 240.00 at Swiggy. UPI Ref No 123456789012.",
                RECEIVED,
                timestamp + 18_000L
        );

        assertNotNull(sms);
        assertNotNull(notification);
        assertEquals("123456789012", sms.referenceId);
        assertEquals(sms.referenceId, notification.referenceId);
        assertEquals("702", notification.accountSuffix);
        assertEquals(PaymentTransactionParser.DEBIT, notification.direction);
        assertEquals(240_00L, notification.amountPaise);
    }

    @Test
    public void specificMerchantAliasWinsOverGenericAmazonAlias() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parseNotification(
                "com.csam.icici.bank.imobile",
                "Card alert",
                "Your card was charged INR 999.00 at Amazon Prime Video.",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals("Prime Video", parsed.merchant);
        assertEquals("Subscriptions", parsed.category);
    }

    @Test
    public void personToPersonUpiTransferUsesTransferCategory() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "VM-SBIINB",
                "UPI transfer of INR 500.00 debited to Rahul successfully.",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(PaymentTransactionParser.DEBIT, parsed.direction);
        assertEquals("Rahul", parsed.merchant);
        assertEquals("Transfers & ATM", parsed.category);
    }

    @Test
    public void depositWordingDoesNotAccidentallyBecomePosCardMode() {
        PaymentTransactionParser.ParsedTransaction parsed = PaymentTransactionParser.parse(
                "AD-ICICIB",
                "INR 500.00 credited to your account as deposit from Rahul.",
                RECEIVED
        );

        assertNotNull(parsed);
        assertEquals(PaymentTransactionParser.CREDIT, parsed.direction);
        assertEquals("Other", parsed.paymentMode);
    }

}
