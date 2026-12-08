package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.drive.AuraBackupManager
import com.example.drive.BackupCategory
import com.example.drive.GoogleDriveClient
import com.example.qr.QrCodeEngine
import androidx.core.content.ContextCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Aura Player", appName)
  }

  @Test
  fun `launcher icons and aura brand drawables resolve without missing resources`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_background))
    assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground))
    assertNotNull(ContextCompat.getDrawable(context, R.drawable.ic_launcher_aura_fg))
    assertNotNull(ContextCompat.getDrawable(context, R.drawable.aura_app_logo))
    assertNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher))
    assertNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round))
  }

  @Test
  fun `google drive pkce verifier and s256 challenge are valid url-safe tokens`() {
    val verifier = GoogleDriveClient.generatePkceVerifier()
    val challenge = GoogleDriveClient.computePkceChallenge(verifier)
    assertTrue(verifier.length >= 43)
    assertTrue(challenge.length >= 43)
    assertNotEquals(verifier, challenge)
    assertTrue(!verifier.contains("=") && !challenge.contains("="))
  }

  @Test
  fun `qr email payload encodes subject and body safely`() {
    val mailto = QrCodeEngine.buildEmailPayload("test@example.com", "Payment Receipt", "Amount Rs 500")
    assertTrue(mailto.startsWith("mailto:test@example.com?"))
    assertTrue(mailto.contains("subject=Payment%20Receipt"))
    assertTrue(mailto.contains("body=Amount%20Rs%20500"))
  }

  @Test
  fun `backup json inspector parses schema counts and categories accurately`() {
    val sampleJson = """
      {
        "app": "Aura Player",
        "schemaVersion": 1,
        "createdAtMs": 1700000000000,
        "data": {
          "notes": [{"id":"n1","title":"Test","content":"Body","createdAt":1,"updatedAt":1,"isPinned":false}],
          "hisabCustomers": [{"id":"c1","name":"Ramesh","phone":"9876543210"}],
          "hisabTransactions": [{"id":"t1","customerId":"c1","amountPaise":50000,"type":"RECEIVED"}],
          "hisabReminders": [],
          "settings": {"theme":"neon_cyan"}
        }
      }
    """.trimIndent()
    val preview = AuraBackupManager.inspectBackupJson(sampleJson).getOrThrow()
    assertEquals(1, preview.schemaVersion)
    assertEquals(1, preview.noteCount)
    assertEquals(1, preview.customerCount)
    assertEquals(1, preview.transactionCount)
    assertTrue(preview.hasSettings)
    assertTrue(BackupCategory.NOTEBOOK_NOTES in preview.availableCategories)
    assertTrue(BackupCategory.HISAB_CUSTOMERS in preview.availableCategories)
    assertTrue(BackupCategory.HISAB_TRANSACTIONS in preview.availableCategories)
    assertTrue(BackupCategory.APP_SETTINGS in preview.availableCategories)
  }
}
