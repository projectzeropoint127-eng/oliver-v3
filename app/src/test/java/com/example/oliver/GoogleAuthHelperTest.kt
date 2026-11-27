package com.example.oliver

import android.app.Activity
import android.content.ContextWrapper
import android.os.Bundle
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.oliver.auth.extractGoogleIdToken
import com.example.oliver.auth.findActivity
import com.example.oliver.auth.mapSignInFailureMessage
import com.example.oliver.auth.resolveWebClientId
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GoogleAuthHelperTest {

    @Test
    fun findActivity_unwrapsNestedContextWrappers() {
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        val wrapped = ContextWrapper(ContextWrapper(activity))

        assertSame(activity, wrapped.findActivity())
        assertNull(RuntimeEnvironment.getApplication().findActivity())
    }

    @Test
    fun resolveWebClientId_returnsGeneratedOAuthClientId() {
        val clientId = resolveWebClientId(RuntimeEnvironment.getApplication())
        assertNotNull(clientId)
        assertTrue(clientId!!.endsWith(".apps.googleusercontent.com"))
    }

    @Test
    fun extractGoogleIdToken_parsesValidBundleAndRejectsUnknownType() {
        val validBundle = Bundle().apply {
            putString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID", "user@example.com")
            putString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID_TOKEN", "header.payload.sig")
        }
        val validCred = CustomCredential(TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, validBundle)
        assertEquals("header.payload.sig", extractGoogleIdToken(validCred))

        val unrelatedCred = CustomCredential("com.example.OTHER_CRED", Bundle())
        assertNull(extractGoogleIdToken(unrelatedCred))
    }

    @Test
    fun mapSignInFailureMessage_mapsCredentialManagerExceptions() {
        assertTrue(mapSignInFailureMessage(NoCredentialException()).contains("No Google account"))
        assertTrue(
            mapSignInFailureMessage(GetCredentialProviderConfigurationException())
                .contains("Google Play services")
        )
        assertTrue(
            mapSignInFailureMessage(GetCredentialUnsupportedException())
                .contains("not supported")
        )
        assertTrue(
            mapSignInFailureMessage(GetCredentialInterruptedException())
                .contains("interrupted")
        )
    }
}
