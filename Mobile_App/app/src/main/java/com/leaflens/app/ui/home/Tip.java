package com.leaflens.app.ui.home;

import androidx.annotation.AttrRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;


/**
 * One tip card in the Home slides.
 * Holds resource IDs only, so the text follows the app language
 * and the colours follow the theme (light/dark).
 */

public class Tip {

    @DrawableRes public final int iconRes;
    @StringRes public final int titleRes;
    @StringRes public final int bodyRes;
    @AttrRes public final int backgroundAttr; //card color > theme att
    @AttrRes public final int contentAttr; //icon + text color > theme att

    public Tip(@DrawableRes int iconRes,
               @StringRes int titleRes,
               @StringRes int bodyRes,
               @AttrRes int backgroundAttr,
               @AttrRes int contentAttr){
        this.iconRes = iconRes;
        this.titleRes = titleRes;
        this.bodyRes = bodyRes;
        this.backgroundAttr = backgroundAttr;
        this.contentAttr = contentAttr;
    }
}
