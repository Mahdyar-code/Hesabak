package com.example.hesabak;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.view.WindowManager;
import android.widget.Toast;

import java.security.SecureRandom;
import java.util.Locale;

final class RecoveryCodeDialog {
    private RecoveryCodeDialog() {}

    static void show(Activity activity, DatabaseHelper dbHelper, String expectedPinHash,
                     Runnable onSaved, Runnable onCancel) {
        SecureRandom random = new SecureRandom();
        String code = String.format(Locale.US, "%08d%08d",
                random.nextInt(100_000_000), random.nextInt(100_000_000));

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("کد بازیابی پین")
                .setMessage("این کد را در جای امن یادداشت کنید. اگر پین را فراموش کنید، برای تعیین پین جدید به این کد نیاز دارید. پس از ذخیره، کد دوباره نمایش داده نمی‌شود.\n\n"
                        + "\u2066" + code + "\u2069")
                .setPositiveButton("یادداشت کردم", null)
                .setNegativeButton(expectedPinHash == null ? "بعداً" : "لغو",
                        (d, which) -> onCancel.run())
                .create();
        dialog.show();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            ContentValues values = new ContentValues();
            values.put("recovery_hash", PinSecurity.hashPin(code));
            int updated = expectedPinHash == null
                    ? dbHelper.getWritableDatabase().update(
                            "settings", values, "id = 1 AND recovery_hash IS NULL", null)
                    : dbHelper.getWritableDatabase().update(
                            "settings", values, "id = 1 AND pin_hash = ?",
                            new String[]{expectedPinHash});
            if (updated != 1) {
                Toast.makeText(activity, "ذخیرهٔ کد بازیابی انجام نشد", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            onSaved.run();
        });
    }
}
