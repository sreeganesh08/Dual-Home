package dev.dualhome

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.res.Resources
import android.os.Binder
import android.os.IBinder
import android.os.UserManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.system.exitProcess

// Only instantiated in a temporary Shizuku process. No caller-supplied operations or user IDs.
class UserChecks : IUserChecks.Stub() {
    override fun destroy() { exitProcess(0) }

    override fun readCapabilities(): IntArray {
        check(android.os.Process.myUid() == 2000)
        val identity = Binder.clearCallingIdentity()
        try {
            // These framework methods vary across releases. Missing APIs are inconclusive.
            val max = runCatching {
                UserManager::class.java.getMethod("getMaxSupportedUsers").invoke(null) as Int
            }.getOrDefault(-1)
            val ui = runCatching {
                val res = Resources.getSystem()
                val id = res.getIdentifier("config_enableMultiUserUI", "bool", "android")
                Class.forName("android.os.SystemProperties").getMethod("getBoolean",
                    String::class.java, Boolean::class.javaPrimitiveType)
                    .invoke(null, "fw.show_multiuserui", res.getBoolean(id)) as Boolean
            }.getOrNull()
            val manager = runCatching {
                val binder = Class.forName("android.os.ServiceManager").getMethod("getService",
                    String::class.java).invoke(null, "user")
                Class.forName("android.os.IUserManager\$Stub").getMethod("asInterface",
                    IBinder::class.java).invoke(null, binder)
            }.getOrNull()
            fun read(method: String) = runCatching {
                Class.forName("android.os.IUserManager").getMethod(method, String::class.java)
                    .invoke(manager, "android.os.usertype.full.SECONDARY")
            }.getOrNull()
            fun flag(value: Boolean?) = when (value) { true -> 1; false -> 0; null -> -1 }
            // A type quota can be unlimited even when the overall device limit is reached.
            return intArrayOf(max, flag(ui), flag(read("isUserTypeEnabled") as? Boolean),
                flag(read("canAddMoreUsersOfType") as? Boolean),
                read("getRemainingCreatableUserCount") as? Int ?: -1)
        } finally {
            Binder.restoreCallingIdentity(identity)
        }
    }
}

internal suspend fun readUserChecks(context: Context): IntArray? {
    val args = Shizuku.UserServiceArgs(ComponentName(context, UserChecks::class.java))
        .daemon(false).processNameSuffix("user_checks").version(18)
    val ready = CompletableDeferred<IBinder?>()
    val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) { ready.complete(service) }
        override fun onServiceDisconnected(name: ComponentName?) { ready.complete(null) }
    }
    return try {
        Shizuku.bindUserService(args, connection)
        val binder = withTimeoutOrNull(6000) { ready.await() } ?: return null
        IUserChecks.Stub.asInterface(binder).readCapabilities()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    } finally {
        runCatching { Shizuku.unbindUserService(args, connection, true) }
    }
}

internal fun flagText(flag: Int?) = when (flag) { 1 -> "yes"; 0 -> "no"; else -> "unknown" }

internal fun capabilities(values: IntArray?): String {
    val data = values?.takeIf { it.size == 5 }
    val max = data?.get(0)?.takeIf { it > 0 }
    val conclusion = when {
        data == null -> "Extended checks unavailable. Verify Shizuku access and refresh."
        data[2] == 0 -> "Android reports the secondary user type is disabled."
        max == 1 -> "Android reports a single-user limit."
        data[3] == 0 || data[4] == 0 -> "The service reports no capacity for another secondary user."
        data[1] == 0 -> "The standard multi-user interface is disabled by configuration."
        else -> "Creation and switching remain unverified."
    }
    return listOf("Maximum users — ${max ?: "unknown"}",
        "Multi-user UI configured — ${flagText(data?.get(1))}",
        "Secondary user type enabled — ${flagText(data?.get(2))}",
        "Secondary type quota available — ${flagText(data?.get(3))}",
        "Remaining secondary slots — ${data?.get(4)?.takeIf { it >= 0 } ?: "unknown"}",
        conclusion).joinToString("\n")
}
