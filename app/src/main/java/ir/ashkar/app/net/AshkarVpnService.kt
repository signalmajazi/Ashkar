package ir.ashkar.app.net

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.ServiceCompat
import ir.ashkar.app.MainActivity
import ir.ashkar.app.R
import ir.ashkar.app.core.DnsLog
import ir.ashkar.app.core.Prefs
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors

/**
 * تونل محلی «فقط DNS»: هیچ ترافیکی از بیرون دستگاه خارج نمی‌شود؛
 * فقط پرس‌وجوهای DNS گرفته، ثبت و در صورت نیاز مسدود می‌شوند و نسخهٔ مسدودنشده
 * با همان سوکت محافظت‌شده به DNS اصلی دستگاه فرستاده می‌شود.
 */
class AshkarVpnService : VpnService() {

    companion object {
        @Volatile
        var running: Boolean = false
            private set

        @Volatile
        var upstreamDns: String = "1.1.1.1"

        const val ACTION_START = "ir.ashkar.app.ACTION_START_VPN"
        const val ACTION_STOP = "ir.ashkar.app.ACTION_STOP_VPN"
        const val ACTION_RELOAD = "ir.ashkar.app.ACTION_RELOAD_VPN"
        private const val CHANNEL = "ashkar_vpn"
        private const val NOTIF_ID = 101
        private const val VPN_ADDR = "10.111.222.1"
        private const val DNS_ADDR = "10.111.222.2"

        /** نمونهٔ زندهٔ سرویس؛ برای خاموش‌کردن مستقیم حتی وقتی running=false است */
        @Volatile
        private var instance: AshkarVpnService? = null

        /** سرویس واقعاً فعال است؟ (تونل برقرار یا نمونهٔ سرویس زنده) */
        fun isActive(): Boolean = running || instance != null

        fun stop(ctx: Context) {
            running = false
            try {
                Prefs.init(ctx)
            } catch (_: Exception) {
            }
            Prefs.vpnWanted = false
            val inst = instance
            if (inst != null) {
                val main = android.os.Looper.getMainLooper()
                if (android.os.Looper.myLooper() === main) {
                    try {
                        inst.shutdownAndStop()
                    } catch (_: Exception) {
                    }
                } else {
                    try {
                        android.os.Handler(main).post {
                            try {
                                inst.shutdownAndStop()
                            } catch (_: Exception) {
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
            // در هر حال از مسیر سیستم هم درخواست توقف می‌دهیم
            try {
                ctx.stopService(Intent(ctx, AshkarVpnService::class.java))
            } catch (_: Exception) {
            }
        }

        /** تونل را با فهرست تازهٔ برنامه‌های اینترنت‌مسدود دوباره می‌سازد (اگر روشن باشد) */
        fun reload(ctx: Context) {
            if (!isActive()) return
            try {
                ctx.startService(
                    Intent(ctx, AshkarVpnService::class.java).setAction(ACTION_RELOAD)
                )
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    private var tun: ParcelFileDescriptor? = null
    private var worker: Thread? = null
    private var pool = Executors.newFixedThreadPool(4)
    private val writeLock = Any()
    private var packetId = 100

    @Volatile
    private var firewallMode = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Prefs.init(this)
        val action = intent?.action
        if (action == ACTION_STOP) {
            Prefs.vpnWanted = false
            shutdownAndStop()
            return START_NOT_STICKY
        }
        if (action == ACTION_START) {
            Prefs.vpnWanted = true
            DnsLog.init(this)
            try {
                startForegroundCompat()
            } catch (_: Exception) {
            }
            if (!running) startTunnel()
            return START_STICKY
        }
        if (action == ACTION_RELOAD) {
            if (!Prefs.vpnWanted) {
                shutdownAndStop()
                return START_NOT_STICKY
            }
            DnsLog.init(this)
            restartTunnel()
            return START_STICKY
        }
        // سرویس بدون اقدام مشخص (مثلاً راه‌اندازی دوباره توسط سیستم) فقط وقتی ادامه می‌دهد
        // که کاربر قبلاً دکمهٔ شروع را زده باشد؛ هرگز خودش VPN را روشن نمی‌کند.
        if (!Prefs.vpnWanted) {
            shutdownAndStop()
            return START_NOT_STICKY
        }
        DnsLog.init(this)
        try {
            startForegroundCompat()
        } catch (_: Exception) {
        }
        if (!running) startTunnel()
        return START_STICKY
    }

    /** خاموش‌کردن کامل سرویس و اعلان آن */
    private fun shutdownAndStop() {
        shutdown()
        try {
            stopSelf()
        } catch (_: Exception) {
        }
    }

    /** پاک‌سازی کامل تونل، اعلان و نخ‌ها هنگام توقف */
    private fun shutdown() {
        running = false
        try {
            tun?.close()
        } catch (_: Exception) {
        }
        tun = null
        try {
            worker?.interrupt()
        } catch (_: Exception) {
        }
        worker = null
        try {
            pool.shutdownNow()
        } catch (_: Exception) {
        }
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_ID)
        } catch (_: Exception) {
        }
    }

    /** بستن تونل قبلی و ساخت دوباره با فهرست تازهٔ برنامه‌های مسدودشده */
    private fun restartTunnel() {
        val wasRunning = running || Prefs.vpnWanted
        running = false
        try {
            tun?.close()
        } catch (_: Exception) {
        }
        tun = null
        if (wasRunning) startTunnel()
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(
                CHANNEL, getString(R.string.vpn_channel_name), NotificationManager.IMPORTANCE_LOW
            )
            ch.description = getString(R.string.vpn_channel_desc)
            nm.createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getBroadcast(
            this, 1,
            Intent(this, VpnActionReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_ashkar)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(null, getString(R.string.vpn_action_stop), stop).build()
            )
        val notif = builder.build()
        val type = if (Build.VERSION.SDK_INT >= 34) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIF_ID, notif, type)
    }

    private fun startTunnel() {
        if (pool.isShutdown) pool = Executors.newFixedThreadPool(4)
        try {
            val blocked = Prefs.blockedApps.filter { it != packageName }.take(30)
            val builder = Builder()
                .addAddress(VPN_ADDR, 32)
                .addDnsServer(DNS_ADDR)
                .setMtu(1500)
            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: Exception) {
            }
            firewallMode = blocked.isNotEmpty()
            if (firewallMode) {
                // فایروال برنامه‌به‌برنامه: فقط ترافیک برنامه‌های انتخاب‌شده وارد تونل می‌شود
                // و همهٔ بسته‌هایشان دور ریخته می‌شود؛ پس عملاً اینترنت ندارند
                // (این روش بدون روت روی همهٔ نسخه‌های اندروید کار می‌کند).
                builder.setSession("آشکار — فایروال برنامه‌ها")
                builder.addRoute("0.0.0.0", 0)
                try {
                    builder.addAddress("fd00:1:fd00:1:fd00:1:fd00:1", 128)
                    builder.addRoute("::", 0)
                } catch (_: Exception) {
                }
                for (pkg in blocked) {
                    try {
                        builder.addAllowedApplication(pkg)
                    } catch (_: Exception) {
                    }
                }
            } else {
                // حالت عادی: تونل «فقط DNS» برای پایش و مسدودکردن دامنهٔ ردیاب‌ها
                builder.setSession("آشکار — پایش DNS")
                builder.addRoute(DNS_ADDR, 32)
            }
            val fd = builder.establish()
            if (fd == null) {
                // اجازهٔ VPN پس گرفته شده یا تونل ساخته نشد؛ نباید اعلان «فعال» باقی بماند
                Prefs.vpnWanted = false
                shutdownAndStop()
                return
            }
            tun = fd
            running = true
            worker = Thread({ loop(fd) }, "ashkar-vpn-loop").also { it.start() }
        } catch (_: Exception) {
            running = false
            Prefs.vpnWanted = false
            shutdownAndStop()
        }
    }

    private fun loop(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buf = ByteArray(32767)
        try {
            while (running) {
                val n = input.read(buf)
                if (n <= 0) continue
                val pkt = buf.copyOf(n)
                try {
                    handle(pkt, output)
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                input.close()
            } catch (_: Exception) {
            }
            try {
                output.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun u8(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF

    private fun handle(pkt: ByteArray, output: FileOutputStream) {
        if (firewallMode) return // بسته‌های برنامه‌های مسدودشده دور ریخته می‌شوند
        if (pkt.size < 28) return
        val version = (u8(pkt, 0) and 0xF0) shr 4
        if (version != 4) return
        val ihl = (u8(pkt, 0) and 0x0F) * 4
        if (ihl < 20 || pkt.size < ihl + 8) return
        val proto = u8(pkt, 9)
        if (proto != 17) return // فقط UDP
        val srcIp = pkt.copyOfRange(12, 16)
        val dstIp = pkt.copyOfRange(16, 20)
        val sport = (u8(pkt, ihl) shl 8) or u8(pkt, ihl + 1)
        val dport = (u8(pkt, ihl + 2) shl 8) or u8(pkt, ihl + 3)
        if (dport != 53) return
        val dns = pkt.copyOfRange(ihl + 8, pkt.size)
        val host = parseQuestion(dns) ?: return
        val blocked = Prefs.blockTrackers && DnsLog.matchesBlocklist(host)
        DnsLog.add(host, blocked)
        val server = upstreamDns
        pool.execute {
            val resp = if (blocked) nxDomain(dns) else forward(dns, server)
            if (resp != null) {
                val reply = buildPacket(dstIp, srcIp, dport, sport, resp)
                synchronized(writeLock) {
                    try {
                        output.write(reply)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    /** نام میزبان را از بخش Question یک بستهٔ DNS می‌خواند */
    private fun parseQuestion(dns: ByteArray): String? {
        if (dns.size < 17) return null
        val qd = (u8(dns, 4) shl 8) or u8(dns, 5)
        if (qd < 1) return null
        val sb = StringBuilder()
        var i = 12
        var guard = 0
        while (i < dns.size && guard < 128) {
            guard++
            val len = u8(dns, i)
            if (len == 0) break
            if (len and 0xC0 == 0xC0) {
                if (i + 1 >= dns.size) return null
                i += 2
                break
            }
            if (i + 1 + len > dns.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (j in 0 until len) {
                val c = u8(dns, i + 1 + j)
                sb.append(if (c in 33..126) c.toChar() else '?')
            }
            i += 1 + len
        }
        val h = sb.toString().trim('.')
        return if (h.isEmpty()) null else h
    }

    /** پاسخ NXDOMAIN محلی برای دامنهٔ مسدود */
    private fun nxDomain(query: ByteArray): ByteArray {
        val r = query.copyOf()
        if (r.size < 12) return r
        r[2] = (u8(r, 2) or 0x80).toByte() // QR = 1
        r[3] = ((u8(r, 3) and 0xF0) or 0x83).toByte() // RA + RCODE=3
        for (i in 6..11) r[i] = 0 // AN/NS/AR = 0
        return r
    }

    /** فرستادن پرس‌وجو به DNS اصلی و گرفتن پاسخ با سوکتی که از تونل خارج است */
    private fun forward(query: ByteArray, server: String): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            protect(socket)
            socket.soTimeout = 4500
            val addr = InetAddress.getByName(server)
            socket.send(DatagramPacket(query, query.size, addr, 53))
            val rb = ByteArray(4096)
            val rp = DatagramPacket(rb, rb.size)
            socket.receive(rp)
            rb.copyOf(rp.length)
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun putShort(b: ByteArray, off: Int, v: Int) {
        b[off] = ((v shr 8) and 0xFF).toByte()
        b[off + 1] = (v and 0xFF).toByte()
    }

    private fun checksum(data: ByteArray, off: Int, len: Int): Int {
        var sum = 0
        var i = off
        val end = off + len
        while (i + 1 < end) {
            sum += (u8(data, i) shl 8) or u8(data, i + 1)
            i += 2
        }
        if (i < end) sum += u8(data, i) shl 8
        while (sum shr 16 != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv() and 0xFFFF
    }

    /** بستهٔ IPv4/UDP پاسخ را می‌سازد */
    private fun buildPacket(
        srcIp: ByteArray, dstIp: ByteArray,
        sport: Int, dport: Int, payload: ByteArray
    ): ByteArray {
        val udpLen = 8 + payload.size
        val total = 20 + udpLen
        val p = ByteArray(total)
        p[0] = 0x45
        putShort(p, 2, total)
        val id = synchronized(this) { packetId = (packetId + 1) and 0xFFFF; packetId }
        putShort(p, 4, id)
        putShort(p, 6, 0x4000) // DF
        p[8] = 64
        p[9] = 17
        System.arraycopy(srcIp, 0, p, 12, 4)
        System.arraycopy(dstIp, 0, p, 16, 4)
        putShort(p, 10, checksum(p, 0, 20))
        putShort(p, 20, sport)
        putShort(p, 22, dport)
        putShort(p, 24, udpLen)
        System.arraycopy(payload, 0, p, 28, payload.size)
        // شبه‌سرآیند UDP: src+dst+0+proto+udpLen
        val pseudo = ByteArray(12 + udpLen)
        System.arraycopy(srcIp, 0, pseudo, 0, 4)
        System.arraycopy(dstIp, 0, pseudo, 4, 4)
        pseudo[8] = 0
        pseudo[9] = 17
        putShort(pseudo, 10, udpLen)
        System.arraycopy(p, 20, pseudo, 12, udpLen)
        var c = checksum(pseudo, 0, pseudo.size)
        if (c == 0) c = 0xFFFF
        putShort(p, 26, c)
        return p
    }

    override fun onRevoke() {
        Prefs.init(this)
        Prefs.vpnWanted = false
        shutdownAndStop()
        super.onRevoke()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        shutdown()
        super.onDestroy()
    }
}
