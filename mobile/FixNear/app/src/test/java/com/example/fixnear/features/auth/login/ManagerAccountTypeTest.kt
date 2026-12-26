package com.example.fixnear.features.auth.login

import org.junit.Assert.*
import org.junit.Test

class ManagerAccountTypeTest {
    @Test
    fun distinguishesOwnerFromEmployedManager() {
        assertEquals(ManagerAccountType.Partner, ManagerAccountType.parse("Partner"))
        assertEquals(ManagerAccountType.Manager, ManagerAccountType.parse("Manager"))
    }

    @Test
    fun missingOrUnknownIdentityDoesNotGrantADestination() {
        for (value in listOf(null, "", "Admin", "partner")) assertNull(
            ManagerAccountType.parse(value)
        )
    }
}
