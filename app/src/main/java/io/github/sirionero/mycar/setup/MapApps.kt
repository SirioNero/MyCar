package io.github.sirionero.mycar.setup

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.car.app.CarAppService
import io.github.sirionero.mycar.host.AndroidAuto
import io.github.sirionero.mycar.host.KnownApps

/**
 * The map apps for the car on this phone. myCar has no map of its own: the car's map is another
 * app's (Vela Maps, Organic Maps, OsmAnd…), and with none on the phone the map's page has nothing
 * to show. Setup and Home then offer to get Vela Maps ([MapInstall]).
 */
object MapApps {

    /** Vela Maps: the one myCar offers to get. */
    const val VELA = "app.vela"

    /**
     * The navigation apps myCar starts by itself as the car connects, by package: the ones the car's
     * grid shows, less those known not to work with myCar and any that turned it down as its host
     * (KnownApps.wontStart), as CarServices.autostart chooses them. One query: light enough for a
     * screen coming back to the front.
     */
    fun usable(context: Context): List<String> {
        val manager = context.packageManager
        val navigation = Intent(CarAppService.SERVICE_INTERFACE).addCategory(CarAppService.CATEGORY_NAVIGATION_APP)
        return runCatching { manager.queryIntentServices(navigation, 0) }.getOrDefault(emptyList())
            .asSequence()
            .map { it.serviceInfo }
            .filter { it.packageName != context.packageName }
            .filterNot { KnownApps.isHidden(it.packageName) }
            .filterNot { AndroidAuto.matches(it.packageName, it.applicationInfo?.loadLabel(manager)?.toString().orEmpty()) }
            .map { it.packageName }
            .distinct()
            .filterNot { KnownApps.wontStart(context, it) }
            .toList()
    }

    fun installed(context: Context, packageName: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess

    /**
     * Google Maps or Waze is on the phone: whoever has one wonders why the car still has no map.
     * They work only with Google's Android Auto, and the words under the offer say so.
     */
    fun hasGoogleOnes(context: Context): Boolean =
        listOf("com.google.android.apps.maps", "com.waze").any { installed(context, it) }

    /**
     * Whether Android already lets myCar hand it apps to install. If not, its installer first sends
     * the driver to a switch in Settings, and the words say so beforehand. True when Android won't
     * tell (a build with no way to install has no use for the answer).
     */
    fun mayInstall(context: Context): Boolean =
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(true)

    /** An app's name as the phone shows it, or its package when the phone won't say. */
    fun label(context: Context, packageName: String): String = runCatching {
        val manager = context.packageManager
        manager.getApplicationInfo(packageName, 0).loadLabel(manager).toString()
    }.getOrDefault(packageName)

    /**
     * Vela Maps is on the phone but may not know where the phone is: it asks for the location the
     * first time it's opened on the phone, and in the car nobody can answer that.
     */
    fun velaNeedsOpening(context: Context): Boolean {
        if (!installed(context, VELA)) return false
        val manager = context.packageManager
        return listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .none { manager.checkPermission(it, VELA) == PackageManager.PERMISSION_GRANTED }
    }

    /** Opens [packageName] on the phone, as its icon would. False if the phone has no way to. */
    fun open(context: Context, packageName: String): Boolean = runCatching {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
