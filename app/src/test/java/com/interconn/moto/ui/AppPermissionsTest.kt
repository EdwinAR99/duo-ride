package com.interconn.moto.ui

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.CAMERA
import android.Manifest.permission.NEARBY_WIFI_DEVICES
import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_PHONE_STATE
import android.Manifest.permission.RECORD_AUDIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPermissionsTest {
    private val none = { _: String -> false }

    private fun start(sdk: Int, granted: Set<String> = emptySet(), asked: Set<String> = emptySet()) =
        AppPermissions.toStart(sdk, { it in granted }, asked).toSet()

    @Test
    fun connectStepByAndroidVersion() {
        fun connect(sdk: Int) = AppPermissions.toRequest(TourStep.CONNECT, sdk, none).toSet()
        assertEquals(setOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION), connect(29))
        assertEquals(setOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, BLUETOOTH_CONNECT), connect(31))
        for (sdk in listOf(33, 34)) assertEquals(setOf(NEARBY_WIFI_DEVICES, BLUETOOTH_CONNECT), connect(sdk))
    }

    @Test
    fun notificationsOnlyFromAndroid13() {
        for (sdk in listOf(29, 31)) assertTrue(AppPermissions.forStep(TourStep.NOTIFICATION, sdk).isEmpty())
        for (sdk in listOf(33, 34)) {
            assertEquals(listOf(POST_NOTIFICATIONS), AppPermissions.toRequest(TourStep.NOTIFICATION, sdk, none))
        }
    }

    @Test
    fun grantedIsNotRequestedAgain() {
        assertTrue(AppPermissions.toRequest(TourStep.TALK, 34) { true }.isEmpty())
        assertEquals(listOf(BLUETOOTH_CONNECT), AppPermissions.toRequest(TourStep.CONNECT, 34) { it == NEARBY_WIFI_DEVICES })
    }

    @Test
    fun skippedTourAsksEverythingButTheCamera() {
        assertEquals(
            setOf(NEARBY_WIFI_DEVICES, BLUETOOTH_CONNECT, RECORD_AUDIO, READ_PHONE_STATE, POST_NOTIFICATIONS), start(34),
        )
        assertEquals(setOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, RECORD_AUDIO, READ_PHONE_STATE), start(29))
    }

    @Test
    fun rejectedOptionalIsNotAskedAgainButRequiredIs() {
        val all = setOf(NEARBY_WIFI_DEVICES, BLUETOOTH_CONNECT, RECORD_AUDIO, READ_PHONE_STATE, POST_NOTIFICATIONS, CAMERA)
        assertEquals(setOf(NEARBY_WIFI_DEVICES, RECORD_AUDIO), start(34, asked = all))
        assertTrue(start(34, granted = setOf(NEARBY_WIFI_DEVICES, RECORD_AUDIO), asked = all).isEmpty())
    }

    @Test
    fun requiredDependsOnTheVersion() {
        assertTrue(AppPermissions.hasRequired(34) { it == NEARBY_WIFI_DEVICES || it == RECORD_AUDIO })
        assertTrue(AppPermissions.hasRequired(31) { it == ACCESS_FINE_LOCATION || it == RECORD_AUDIO })
        // Solo la ubicación aproximada no basta para Wi-Fi Direct.
        assertFalse(AppPermissions.hasRequired(31) { it == ACCESS_COARSE_LOCATION || it == RECORD_AUDIO })
        assertFalse(AppPermissions.hasRequired(34) { it == NEARBY_WIFI_DEVICES })
    }
}
