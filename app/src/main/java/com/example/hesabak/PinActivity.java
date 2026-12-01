
package com.example.hesabak;

import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.time.LocalDateTime;

public class PinActivity extends ThemedActivity {

    EditText etPin;
    Button btnContinue;
    DatabaseHelper dbHelper;
    boolean isFirstTime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_pin);
        View scroll = findViewById(R.id.pinScroll);
        boolean light = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_NO;
        WindowCompat.getInsetsController(getWindow(), scroll).setAppearanceLightStatusBars(light);
        WindowCompat.getInsetsController(getWindow(), scroll).setAppearanceLightNavigationBars(light);
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            Insets padding = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(padding.left, padding.top, padding.right, padding.bottom);
            return insets;
        });

        etPin = findViewById(R.id.etPin);
        btnContinue = findViewById(R.id.btnContinue);
        dbHelper = new DatabaseHelper(this);

        // Check whether a PIN already exists
        try (Cursor cursor = dbHelper.getReadableDatabase()
                .rawQuery(
                        "SELECT pin_hash FROM settings WHERE id = 1",
                        null)) {

            isFirstTime = !cursor.moveToFirst();
        }

        TextView prompt = findViewById(R.id.pinPrompt);
        prompt.setText(isFirstTime ? R.string.pin_prompt_setup : R.string.pin_prompt_login);
        btnContinue.setText(isFirstTime ? R.string.pin_action_setup : R.string.pin_action_login);
        etPin.setOnEditorActionListener((view, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) {
                btnContinue.performClick();
                return true;
            }
            return false;
        });

        Button forgotPin = findViewById(R.id.btnForgotPin);
        forgotPin.setVisibility(isFirstTime ? View.GONE : View.VISIBLE);
        forgotPin.setOnClickListener(v -> showResetDialog());

        btnContinue.setOnClickListener(v -> {

            String pin = etPin.getText().toString();

            // Validate PIN
            if (!pin.matches("[0-9]{4}")) {
                etPin.setError("رمز باید دقیقاً ۴ رقم باشد");
                return;
            }

            if (isFirstTime) {

                // Create a secure hash
                String hashedPin = PinSecurity.hashPin(pin);

                ContentValues values = new ContentValues();

                values.put("id", 1);
                values.put("pin_hash", hashedPin);
                values.put(
                        "created_at",
                        LocalDateTime.now().toString()
                );

                long result = dbHelper.getWritableDatabase()
                        .insert("settings", null, values);

                if (result != -1) {

                    Toast.makeText(
                            this,
                            "رمز موفقانه تعیین شد",
                            Toast.LENGTH_SHORT
                    ).show();

                    isFirstTime = false;
                    prompt.setText(R.string.pin_prompt_login);
                    btnContinue.setText(R.string.pin_action_login);
                    forgotPin.setVisibility(View.VISIBLE);
                    etPin.setText("");
                    continueAfterAuthentication();

                } else {

                    Toast.makeText(
                            this,
                            "خطا در ذخیره رمز",
                            Toast.LENGTH_SHORT
                    ).show();
                }

            } else {

                // Read saved PIN hash
                String storedHash;

                try (Cursor cursor = dbHelper.getReadableDatabase()
                        .rawQuery(
                                "SELECT pin_hash FROM settings WHERE id = 1",
                                null)) {

                    if (!cursor.moveToFirst()) {
                        Toast.makeText(
                                this,
                                "رمز ذخیره‌شده پیدا نشد",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    storedHash = cursor.getString(0);
                }

                // Verify entered PIN
                if (PinSecurity.verifyPin(pin, storedHash)) {

                    // Upgrade old SHA-256 hash to PBKDF2
                    if (PinSecurity.isLegacyHash(storedHash)) {

                        ContentValues values = new ContentValues();

                        values.put(
                                "pin_hash",
                                PinSecurity.hashPin(pin)
                        );

                        SQLiteDatabase db =
                                dbHelper.getWritableDatabase();

                        int updated = db.update(
                                "settings",
                                values,
                                "id = ?",
                                new String[]{"1"}
                        );

                        if (updated != 1) {
                            Toast.makeText(
                                    this,
                                    "خطا در به‌روزرسانی امنیت رمز",
                                    Toast.LENGTH_SHORT
                            ).show();
                            return;
                        }
                    }

                    continueAfterAuthentication();

                } else {

                    Toast.makeText(
                            this,
                            "رمز اشتباه است",
                            Toast.LENGTH_SHORT
                    ).show();

                    etPin.setText("");
                }
            }
        });
    }

    private String readRecoveryHash() {
        try (Cursor cursor = dbHelper.getReadableDatabase().rawQuery(
                "SELECT recovery_hash FROM settings WHERE id = 1", null)) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }

    private void continueAfterAuthentication() {
        WindowCompat.getInsetsController(getWindow(), etPin).hide(WindowInsetsCompat.Type.ime());
        if (readRecoveryHash() != null) {
            openMain();
            return;
        }

        RecoveryCodeDialog.show(this, dbHelper, null, this::openMain, this::openMain);
    }

    private void showResetDialog() {
        String recoveryHash = readRecoveryHash();
        if (recoveryHash == null) {
            new AlertDialog.Builder(this)
                    .setTitle("بازیابی پین")
                    .setMessage("برای این حسابک هنوز کد بازیابی ثبت نشده است. اگر پین فعلی را به یاد دارید، وارد شوید تا کد بازیابی بسازید.")
                    .setPositiveButton("باشه", null)
                    .show();
            return;
        }

        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        fields.setPadding(padding, 0, padding, 0);
        EditText recoveryCode = addResetField(fields, "کد بازیابی ۱۶ رقمی", 16);
        EditText newPin = addResetField(fields, "پین جدید", 4);
        EditText confirmPin = addResetField(fields, "تکرار پین جدید", 4);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("بازیابی پین")
                .setView(fields)
                .setNegativeButton("لغو", null)
                .setPositiveButton("ذخیرهٔ پین جدید", null)
                .create();
        dialog.show();
        secureDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String code = recoveryCode.getText().toString();
            String pin = newPin.getText().toString();
            if (!pin.matches("[0-9]{4}")) {
                newPin.setError("پین باید دقیقاً ۴ رقم باشد");
                return;
            }
            if (!pin.equals(confirmPin.getText().toString())) {
                confirmPin.setError("تکرار پین با پین جدید یکسان نیست");
                return;
            }
            if (!code.matches("[0-9]{16}") || !PinSecurity.verifyPin(code, recoveryHash)) {
                recoveryCode.setError("کد بازیابی معتبر نیست");
                return;
            }

            ContentValues values = new ContentValues();
            values.put("pin_hash", PinSecurity.hashPin(pin));
            values.putNull("recovery_hash");
            int updated = dbHelper.getWritableDatabase().update(
                    "settings", values, "id = 1 AND recovery_hash = ?", new String[]{recoveryHash});
            if (updated != 1) {
                Toast.makeText(this, "ذخیرهٔ پین جدید انجام نشد", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            etPin.setText("");
            Toast.makeText(this, "پین تغییر کرد. با پین جدید وارد شوید.", Toast.LENGTH_LONG).show();
        });
    }

    private EditText addResetField(LinearLayout fields, String hint, int length) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(length)});
        input.setSaveEnabled(false);
        fields.addView(input);
        return input;
    }

    private void secureDialog(AlertDialog dialog) {
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void openMain() {

        Intent intent = new Intent(
                PinActivity.this,
                MainActivity.class
        );

        startActivity(intent);
        finish();
    }
}
