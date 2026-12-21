package com.frogobox.urlads.internal.lifecycle

import android.app.Activity

internal object ActivityStateGuard {
    fun isUsable(activity: Activity?): Boolean =
        activity != null && !activity.isFinishing && !activity.isDestroyed
}
