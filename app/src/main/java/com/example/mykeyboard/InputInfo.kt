package com.example.mykeyboard

import android.text.InputType
import android.view.inputmethod.EditorInfo

// লেখার ঘরটা কেমন ধরনের, সেটা এখান থেকে জানা যায়
class InputInfo(
    val isPassword: Boolean,      // পাসওয়ার্ড ঘর (কপি জমানো হবে না)
    val isSearch: Boolean,        // সার্চ বক্স (এন্টারের জায়গায় সার্চ আইকন)
    val isNumberField: Boolean,   // নাম্বার বা ফোনের ঘর (নাম্বার প্লেট খোলে)
    val isEmail: Boolean,         // ইমেইল ঘর (এখনো কাজে লাগছে না)
    val isUrl: Boolean            // ওয়েব ঠিকানার ঘর (এখনো কাজে লাগছে না)
) {

    companion object {

        fun from(info: EditorInfo?): InputInfo {
            val type = info?.inputType ?: 0
            val cls = type and InputType.TYPE_MASK_CLASS
            val variation = type and InputType.TYPE_MASK_VARIATION

            val password = (cls == InputType.TYPE_CLASS_TEXT && (
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                )) || (cls == InputType.TYPE_CLASS_NUMBER &&
                variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)

            val options = info?.imeOptions ?: 0
            val action = options and EditorInfo.IME_MASK_ACTION
            val noAction = (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            val search = !noAction && action == EditorInfo.IME_ACTION_SEARCH

            val number = cls == InputType.TYPE_CLASS_NUMBER ||
                cls == InputType.TYPE_CLASS_PHONE

            val email = cls == InputType.TYPE_CLASS_TEXT && (
                variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                )

            val url = cls == InputType.TYPE_CLASS_TEXT &&
                variation == InputType.TYPE_TEXT_VARIATION_URI

            return InputInfo(
                isPassword = password,
                isSearch = search,
                isNumberField = number,
                isEmail = email,
                isUrl = url
            )
        }
    }
}
