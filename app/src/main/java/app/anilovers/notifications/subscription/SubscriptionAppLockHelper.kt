package app.anilovers.notifications.subscription

import app.anilovers.others.calc.CalcActivity
import app.anilovers.settings.saving.PrefManager
import app.anilovers.settings.saving.PrefName

object SubscriptionAppLockHelper {
    fun isAppLocked(): Boolean {
        return PrefManager.getVal<String>(PrefName.AppPassword).isNotEmpty() && !CalcActivity.hasPermission
    }
}