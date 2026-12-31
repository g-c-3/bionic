package io.github.gc3.myourai.ui.lock

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/** Asks the phone to prove who is holding it. The phone shows the screen; the app learns only yes or no. */
object PhoneCheck {
    /** True when the phone has a PIN, pattern or password. */
    fun hasScreenLock(context: Context) =
        context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    @Suppress("DEPRECATION")
    fun hasBiometric(context: Context): Boolean {
        val manager = context.getSystemService(BiometricManager::class.java)
        val result = if (Build.VERSION.SDK_INT >= 30) {
            manager.canAuthenticate(Authenticators.BIOMETRIC_STRONG)
        } else {
            manager.canAuthenticate()
        }
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    /** Fingerprint or face only; the other button goes back to the passcode. */
    fun biometric(context: Context, title: String, usePasscode: String, proved: () -> Unit) {
        val builder = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setNegativeButton(usePasscode, context.mainExecutor) { _, _ -> }
        if (Build.VERSION.SDK_INT >= 30) builder.setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG)
        ask(context, builder.build(), proved)
    }

    /** The phone's screen lock, for a forgotten passcode. */
    @Suppress("DEPRECATION")
    fun screenLock(context: Context, title: String, proved: () -> Unit) {
        val builder = BiometricPrompt.Builder(context).setTitle(title)
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
        } else {
            builder.setDeviceCredentialAllowed(true)
        }
        ask(context, builder.build(), proved)
    }

    private fun ask(context: Context, prompt: BiometricPrompt, proved: () -> Unit) {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            // Cancelled or failed: the lock screen is still there, so there is nothing to do.
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = proved()
        }
        prompt.authenticate(CancellationSignal(), context.mainExecutor, callback)
    }
}
