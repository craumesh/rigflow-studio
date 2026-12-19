package com.ownProject.rigflow.test;

import java.util.Locale;
import java.util.concurrent.Callable;

/** Runs code with the default locale (all categories) set to another one and puts the old values back (as LocaleRootTest does). */
public final class WithLocale {
    private WithLocale() {
    }

    public static <T> T call(Locale locale, Callable<T> body) throws Exception {
        Locale previousDefault = Locale.getDefault();
        Locale previousFormat = Locale.getDefault(Locale.Category.FORMAT);
        Locale previousDisplay = Locale.getDefault(Locale.Category.DISPLAY);
        try {
            Locale.setDefault(locale);
            return body.call();
        } finally {
            Locale.setDefault(previousDefault);
            Locale.setDefault(Locale.Category.FORMAT, previousFormat);
            Locale.setDefault(Locale.Category.DISPLAY, previousDisplay);
        }
    }
}
