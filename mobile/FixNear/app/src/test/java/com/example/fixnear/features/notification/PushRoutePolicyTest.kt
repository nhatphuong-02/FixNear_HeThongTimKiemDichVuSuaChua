package com.example.fixnear.features.notification

import com.example.fixnear.core.push.*
import org.junit.Assert.assertEquals
import org.junit.Test

class PushRoutePolicyTest {
    @Test
    fun loggedOutRecipientMustSignIn() {
        assertEquals(PushDestination.SignIn, PushRoutePolicy.destination(-1, 42, 7))
    }

    @Test
    fun switchingAccountsNeverOpensPreviousRecipientsRecord() {
        assertEquals(PushDestination.WrongAccount, PushRoutePolicy.destination(51, 42, 7))
    }

    @Test
    fun matchingRecipientCanOpenAuthenticatedDetail() {
        assertEquals(PushDestination.Detail, PushRoutePolicy.destination(42, 42, 7))
    }

    @Test
    fun notificationWithoutRecordOpensList() {
        assertEquals(PushDestination.List, PushRoutePolicy.destination(42, 42, 0))
    }

    @Test
    fun invalidNegativeRecordDoesNotBecomeADeepLink() {
        assertEquals(PushDestination.List, PushRoutePolicy.destination(42, 0, -5))
    }
}
