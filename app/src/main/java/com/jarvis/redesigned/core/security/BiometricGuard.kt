package com.jarvis.redesigned.core.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class BiometricCapability(val label: String) {
    READY("Biometric / Device Lock Ready"),
    NONE_ENROLLED("No Lock Screen Enrolled"),
    UNAVAILABLE("Hardware Unavailable")
}

@Singleton
class BiometricGuard @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val authenticators =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun checkCapability(): BiometricCapability {
        val bm = BiometricManager.from(context)
        return when (bm.canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapability.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapability.NONE_ENROLLED
            else -> BiometricCapability.UNAVAILABLE
        }
    }

    fun authenticate(
        activity: FragmentActivity?,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onDenied: (String) -> Unit
    ) {
        if (activity == null) {
            onDenied("Unable to open biometric prompt right now.")
            return
        }
        val cap = checkCapability()
        if (cap != BiometricCapability.READY) {
            // Do not lock users out on devices without screen lock configured
            onSuccess()
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onDenied("Authentication cancelled: $errString")
                }

                override fun onAuthenticationFailed() {
                    // User can retry inside the system biometric sheet
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(info)
    }
}
