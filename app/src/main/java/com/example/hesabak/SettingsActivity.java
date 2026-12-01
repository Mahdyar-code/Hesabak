package com.example.hesabak;

import android.app.AlertDialog;
import android.content.ContentValues;
import android.database.Cursor;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

public class SettingsActivity extends ThemedActivity {
    private static final String[] THEMES = {"تیره", "روشن", "مطابق سیستم"};
    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        dbHelper = new DatabaseHelper(this);

        findViewById(R.id.settingsBack).setOnClickListener(v -> finish());
        findViewById(R.id.settingsPin).setOnClickListener(v -> showPinDialog(true));
        findViewById(R.id.settingsRecovery).setOnClickListener(v -> showPinDialog(false));
        Button theme = findViewById(R.id.settingsTheme);
        theme.setText("تم برنامه · " + THEMES[selectedTheme()]);
        theme.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("تم برنامه")
                .setSingleChoiceItems(THEMES, selectedTheme(), (dialog, selected) -> {
                    dialog.dismiss();
                    selectTheme(selected);
                })
                .setNegativeButton("لغو", null)
                .show());
    }

    private void showPinDialog(boolean changePin) {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setLayoutDirection(LinearLayout.LAYOUT_DIRECTION_RTL);
        int padding = Math.round(24 * getResources().getDisplayMetrics().density);
        fields.setPadding(padding, 0, padding, 0);

        EditText current = addPinField(fields, "پین فعلی");
        EditText replacement = changePin ? addPinField(fields, "پین جدید") : null;
        EditText confirmation = changePin ? addPinField(fields, "تکرار پین جدید") : null;

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(changePin ? "تغییر پین" : "ساخت کد بازیابی تازه")
                .setView(fields)
                .setPositiveButton(changePin ? "ذخیره" : "ادامه", null)
                .setNegativeButton("لغو", null)
                .create();
        dialog.show();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String entered = current.getText().toString();
            String savedHash = readPinHash();
            if (savedHash == null || !entered.matches("[0-9]{4}")
                    || !PinSecurity.verifyPin(entered, savedHash)) {
                current.setError("پین فعلی درست نیست");
                return;
            }

            if (!changePin) {
                dialog.dismiss();
                RecoveryCodeDialog.show(this, dbHelper, savedHash,
                        () -> showMessage("کد بازیابی تازه ذخیره شد"), () -> {});
                return;
            }

            String newPin = replacement.getText().toString();
            if (!newPin.matches("[0-9]{4}")) {
                replacement.setError("پین باید دقیقاً ۴ رقم باشد");
                return;
            }
            if (!newPin.equals(confirmation.getText().toString())) {
                confirmation.setError("تکرار پین با پین جدید یکسان نیست");
                return;
            }

            ContentValues values = new ContentValues();
            values.put("pin_hash", PinSecurity.hashPin(newPin));
            int updated = dbHelper.getWritableDatabase().update(
                    "settings", values, "id = 1 AND pin_hash = ?", new String[]{savedHash});
            if (updated == 1) {
                dialog.dismiss();
                showMessage("پین تغییر کرد");
            } else {
                showMessage("ذخیرهٔ پین انجام نشد");
            }
        });
    }

    private String readPinHash() {
        try (Cursor cursor = dbHelper.getReadableDatabase().rawQuery(
                "SELECT pin_hash FROM settings WHERE id = 1", null)) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }

    private EditText addPinField(LinearLayout fields, String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        input.setSaveEnabled(false);
        fields.addView(input);
        return input;
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        dbHelper.close();
        super.onDestroy();
    }
}
