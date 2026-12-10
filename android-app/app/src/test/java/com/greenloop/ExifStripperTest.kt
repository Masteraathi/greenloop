package com.greenloop

import androidx.exifinterface.media.ExifInterface
import com.greenloop.camera.ExifStripper
import org.junit.Assert.assertTrue
import org.junit.Test

class ExifStripperTest {
    @Test
    fun sensitiveTagsIncludeGpsAndDeviceSerial() {
        assertTrue(ExifStripper.SENSITIVE_TAGS.contains(ExifInterface.TAG_GPS_LATITUDE))
        assertTrue(ExifStripper.SENSITIVE_TAGS.contains(ExifInterface.TAG_GPS_LONGITUDE))
        assertTrue(ExifStripper.SENSITIVE_TAGS.contains(ExifInterface.TAG_BODY_SERIAL_NUMBER))
    }
}
