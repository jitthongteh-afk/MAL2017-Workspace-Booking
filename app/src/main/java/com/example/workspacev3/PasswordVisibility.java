package com.example.workspacev3;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;

/** Accessible password visibility control. Does not change authentication or stored values. */
final class PasswordVisibility {
    private PasswordVisibility() { }

    static void bind(EditText password) {
        if (password == null) throw new IllegalStateException("Password input is missing");
        if (password.getParent() instanceof FrameLayout
                && "workspace_password_toggle".equals(((View) password.getParent()).getTag())) return;
        ViewGroup parent = (ViewGroup) password.getParent();
        int position = parent.indexOfChild(password);
        ViewGroup.LayoutParams original = password.getLayoutParams();
        float density = password.getResources().getDisplayMetrics().density;
        int touch = Math.round(48 * density);
        int extra = Math.round(56 * density);
        int iconPadding = Math.round(12 * density);

        FrameLayout container = new FrameLayout(password.getContext());
        container.setTag("workspace_password_toggle");
        parent.removeView(password);
        parent.addView(container, position, original);
        container.addView(password, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        password.setPaddingRelative(password.getPaddingStart(), password.getPaddingTop(),
                Math.max(password.getPaddingEnd(), extra), password.getPaddingBottom());

        ImageButton eye = new ImageButton(password.getContext());
        eye.setBackgroundColor(Color.TRANSPARENT);
        eye.setPadding(iconPadding, iconPadding, iconPadding, iconPadding);
        eye.setImageTintList(ColorStateList.valueOf(0xFFB4D2E8));
        eye.setFocusable(true);
        eye.setContentDescription("Show password");
        eye.setImageResource(R.drawable.ic_password_eye);
        FrameLayout.LayoutParams eyeParams = new FrameLayout.LayoutParams(touch, touch,
                Gravity.END | Gravity.CENTER_VERTICAL);
        container.addView(eye, eyeParams);

        final Typeface font = password.getTypeface();
        password.setTransformationMethod(PasswordTransformationMethod.getInstance());
        password.setTypeface(font);
        eye.setOnClickListener(v -> {
            int start = password.getSelectionStart();
            int end = password.getSelectionEnd();
            boolean reveal = password.getTransformationMethod() != null;
            password.setTransformationMethod(reveal ? null : PasswordTransformationMethod.getInstance());
            password.setTypeface(font);
            int length = password.length();
            if (start >= 0 && end >= 0) {
                password.setSelection(Math.min(start, length), Math.min(end, length));
            }
            eye.setImageResource(reveal ? R.drawable.ic_password_eye_off : R.drawable.ic_password_eye);
            eye.setContentDescription(reveal ? "Hide password" : "Show password");
        });
    }
}
