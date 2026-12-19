package org.phoneblocker.android;

import android.app.*;
import android.content.*;
import android.hardware.biometrics.*;
import android.os.*;

/** Device authentication only opens the UI. It has no reference to the reset secret. */
final class Login {
    static final int CREDENTIAL = 805;
    private final Activity host;
    private final KeyguardManager keyguard;
    private CancellationSignal signal;
    private boolean legacy;
    private final Runnable success;
    private final Runnable retry;

    Login(Activity activity,Runnable verified,Runnable cancelled) {
        host = activity;
        keyguard = host.getSystemService(KeyguardManager.class);
        success = verified;
        retry = cancelled;
    }
    boolean secured() { return keyguard != null && keyguard.isDeviceSecure(); }
    boolean authenticating() { return signal != null || legacy; }
    boolean biometric() {
        if (Build.VERSION.SDK_INT < 30) return false;
        BiometricManager manager = host.getSystemService(BiometricManager.class);
        return manager != null && manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            == BiometricManager.BIOMETRIC_SUCCESS;
    }
    void request() {
        if (authenticating() || host.isDestroyed() || host.isFinishing()) return;
        if (!secured()) { retry.run(); return; }
        try {
            if (Build.VERSION.SDK_INT >= 30) modern();
            else credential();
        } catch (RuntimeException error) {
            signal = null;
            legacy = false;
            retry.run();
        }
    }
    private void credential() {
        Intent challenge = keyguard.createConfirmDeviceCredentialIntent("Phone Blocker","Подтвердите вход");
        if (challenge == null) { retry.run(); return; }
        legacy = true;
        host.startActivityForResult(challenge,CREDENTIAL);
    }
    private void modern() {
        CancellationSignal current = new CancellationSignal();
        signal = current;
        BiometricPrompt prompt = new BiometricPrompt.Builder(host)
            .setTitle("Вход в Phone Blocker")
            .setSubtitle("Пауза останется в силе")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG |
                BiometricManager.Authenticators.DEVICE_CREDENTIAL).build();
        prompt.authenticate(current,host.getMainExecutor(),new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                if (current != signal) return;
                signal = null;
                success.run();
            }
            @Override public void onAuthenticationError(int code,CharSequence reason) {
                if (current != signal) return;
                signal = null;
                retry.run();
            }
        });
    }
    void result(int result) {
        if (!legacy) return;
        legacy = false;
        if (result == Activity.RESULT_OK) success.run();
        else retry.run();
    }
    void cancel() {
        CancellationSignal old = signal;
        signal = null;
        if (old != null) old.cancel();
    }
}
