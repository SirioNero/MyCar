package io.github.sirionero.mycar.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.annotation.RequiresApi
import io.github.sirionero.mycar.MyCarLog
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Finds Wireless debugging's two services on this phone, the way adb finds them on a computer (mDNS):
 * "_adb-tls-pairing._tcp" while Android's pairing dialog is open, "_adb-tls-connect._tcp" while Wireless
 * debugging is on. Both named after the phone's own id for Wireless debugging (its GUID, which the pairing
 * also gives back). Only a service whose address is one of this phone's own counts: myCar then connects to
 * it at 127.0.0.1, never to another device. From Android 17 the search needs the home network permission
 * (NsdService: ACCESS_LOCAL_NETWORK).
 */
internal class AdbServiceFinder(context: Context) {

    class Found(val name: String, val port: Int)

    private val nsd = context.getSystemService(NsdManager::class.java)

    /**
     * The first service of [type] on this phone (named [name], if not null) in [timeoutMs], or null; on a
     * thread that can wait. [failed] says why there was none, if Android said.
     */
    fun find(type: String, name: String?, timeoutMs: Long, failed: (String) -> Unit = {}): Found? {
        val result = AtomicReference<Found?>()
        val done = CountDownLatch(1)
        // Android may still hand a service's news over after the search ends (its unregistering, a late update):
        // an executor that never refuses. A shut-down one made NsdManager's thread throw RejectedExecutionException,
        // which took myCar down (CI, Android 16 and 17). The callbacks only compare and count down.
        val executor = Executor { it.run() }
        val ours = ownAddresses()
        val resolving = java.util.concurrent.atomic.AtomicBoolean(false)
        val queue = java.util.concurrent.ConcurrentLinkedQueue<NsdServiceInfo>()
        // What the search saw, for the log: how many services, how many resolves failed and the last code. No names.
        val seen = java.util.concurrent.atomic.AtomicInteger(0)
        val failures = java.util.concurrent.atomic.AtomicInteger(0)
        val lastFailure = java.util.concurrent.atomic.AtomicInteger(0)
        val retries = java.util.concurrent.atomic.AtomicInteger(0)
        val retry = android.os.Handler(android.os.Looper.getMainLooper())

        fun take(info: NsdServiceInfo, addresses: List<InetAddress>, port: Int) {
            val mine = addresses.any { a -> ours.any { it == plain(a) } }
            MyCarLog.i("wireless debugging: ${type.substringBefore('.')} found, ${if (mine) "on this phone" else "not on this phone"}")
            if (mine && port in 1..65535 && result.compareAndSet(null, Found(info.serviceName, port))) done.countDown()
        }

        fun resolveNext() {
            if (Build.VERSION.SDK_INT >= 34 || !resolving.compareAndSet(false, true)) return
            val info = queue.poll() ?: run { resolving.set(false); return }
            @Suppress("DEPRECATION")
            val asked = runCatching {
                nsd.resolveService(info, object : NsdManager.ResolveListener {
                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        take(resolved, listOfNotNull(resolved.host), resolved.port)
                        resolving.set(false); resolveNext()
                    }
                    override fun onResolveFailed(failedInfo: NsdServiceInfo, errorCode: Int) {
                        failures.incrementAndGet()
                        lastFailure.set(errorCode)
                        // Before Android 14 Android resolves one service at a time for an app: one still under way (the
                        // pairing window's, a moment ago) makes this one fail at once. Asked again a moment later.
                        if (errorCode == NsdManager.FAILURE_ALREADY_ACTIVE && retries.incrementAndGet() <= 20 && done.count > 0) {
                            queue += failedInfo
                            retry.postDelayed({ resolving.set(false); resolveNext() }, 300)
                        } else {
                            resolving.set(false); resolveNext()
                        }
                    }
                })
            }
            if (asked.isFailure) {
                failures.incrementAndGet()
                resolving.set(false)
            }
        }

        val callbacks = mutableListOf<Any>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                failed(if (errorCode == NsdManager.FAILURE_PERMISSION_DENIED) "permission" else "error $errorCode")
                done.countDown()
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                seen.incrementAndGet()
                if (name != null && serviceInfo.serviceName != name) return
                if (Build.VERSION.SDK_INT >= 34) {
                    val callback = watch(serviceInfo, executor) { info -> take(info, info.hostAddresses, info.port) }
                    synchronized(callbacks) { callbacks += callback }
                } else {
                    queue += serviceInfo
                    resolveNext()
                }
            }
        }
        try {
            nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            failed(e.javaClass.simpleName)
            return null
        }
        try {
            done.await(timeoutMs, TimeUnit.MILLISECONDS)
        } finally {
            runCatching { nsd.stopServiceDiscovery(listener) }
            if (Build.VERSION.SDK_INT >= 34) synchronized(callbacks) { callbacks.forEach { unwatch(it) } }
            retry.removeCallbacksAndMessages(null)
        }
        if (result.get() == null) {
            MyCarLog.i(
                "wireless debugging: ${type.substringBefore('.')}: none on this phone in ${timeoutMs / 1000} s " +
                    "(${seen.get()} seen, ${failures.get()} resolves failed${if (failures.get() > 0) ", last code ${lastFailure.get()}" else ""})",
            )
        }
        return result.get()
    }

    /** Android 14 on: the service's addresses and port as they come, from a callback of its own. */
    @RequiresApi(34)
    private fun watch(info: NsdServiceInfo, executor: Executor, updated: (NsdServiceInfo) -> Unit): Any {
        val callback = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {}
            override fun onServiceUpdated(serviceInfo: NsdServiceInfo) = updated(serviceInfo)
            override fun onServiceLost() {}
            override fun onServiceInfoCallbackUnregistered() {}
        }
        runCatching { nsd.registerServiceInfoCallback(info, executor, callback) }
        return callback
    }

    @RequiresApi(34)
    private fun unwatch(callback: Any) {
        runCatching { nsd.unregisterServiceInfoCallback(callback as NsdManager.ServiceInfoCallback) }
    }

    companion object {
        const val PAIRING = "_adb-tls-pairing._tcp"
        const val CONNECT = "_adb-tls-connect._tcp"

        /** The addresses of this phone's own interfaces, without an IPv6 scope. */
        fun ownAddresses(): Set<InetAddress> = runCatching {
            NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }.map { plain(it) }.toSet()
        }.getOrDefault(emptySet())

        private fun plain(a: InetAddress): InetAddress = InetAddress.getByAddress(a.address)
    }
}
