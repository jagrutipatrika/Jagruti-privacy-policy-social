package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.util.ImageCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Jagruti Patrika", appName)
  }

  @Test
  fun `renderCroppedAvatarJpeg produces square 512x512 jpeg`() {
    val source = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888)
    val bytes = ImageCodec.renderCroppedAvatarJpeg(
      source = source,
      zoom = 1.8f,
      offsetXFraction = 0.4f,
      offsetYFraction = -0.3f,
      outputSize = 512
    )
    source.recycle()
    assertTrue(bytes.isNotEmpty())
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    assertNotNull(decoded)
    assertEquals(512, decoded.width)
    assertEquals(512, decoded.height)
    decoded.recycle()
  }
}
