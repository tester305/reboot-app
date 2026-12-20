package com.ornek.rebootapp

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()
    private var isRootAvailable: Boolean? = null

    private lateinit var statusCard: LinearLayout
    private lateinit var statusTitle: TextView
    private lateinit var statusSubtitle: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#FAFAFA"))
        }

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(16)
            setPadding(pad, pad, pad, pad)
        }

        // 1. ÖNCE SEÇENEK BUTONLARI (ÜSTTE)
        RebootTarget.values().forEach { target ->
            val btn = Button(this).apply {
                text = target.title
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = roundedBg(Color.parseColor("#6200EE"), 8)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(54)
                ).apply {
                    bottomMargin = dp(12)
                }
                setOnClickListener {
                    if (isRootAvailable == true) {
                        showRootConfirmDialog(target)
                    } else {
                        showNonRootDialog(target)
                    }
                }
            }
            rootLayout.addView(btn)
        }

        // 2. ALT KISIM: BAŞLIK
        val headerText = TextView(this).apply {
            text = "Hızlı Reboot Menüsü"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#212121"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(12)
            }
        }
        rootLayout.addView(headerText)

        // DURUM KARTI
        statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pad = dp(16)
            setPadding(pad, pad, pad, pad)
            background = roundedBg(Color.parseColor("#E0E0E0"), 12)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        }

        val statusTextCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        statusTitle = TextView(this).apply {
            text = "Root yetkisi kontrol ediliyor..."
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#212121"))
        }

        statusSubtitle = TextView(this).apply {
            text = "Doğrudan reboot engelli. Tuş kombinasyonu ve ADB komutları gösterilir."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#424242"))
        }

        statusTextCol.addView(statusTitle)
        statusTextCol.addView(statusSubtitle)

        val refreshBtn = Button(this).apply {
            text = "Yenile"
            isAllCaps = false
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(Color.parseColor("#6200EE"))
            setOnClickListener { refreshRootStatus() }
        }

        statusCard.addView(statusTextCol)
        statusCard.addView(refreshBtn)
        rootLayout.addView(statusCard)

        // GELİŞTİRİCİ SEÇENEKLERİ BUTONU
        val devBtn = Button(this).apply {
            text = "Geliştirici Seçeneklerini Aç (ADB / USB Hata Ayıklama)"
            isAllCaps = false
            setTextColor(Color.parseColor("#6200EE"))
            background = outlinedBg(Color.parseColor("#6200EE"), 8)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                try {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                } catch (e: Exception) {
                    Toast.makeText(
                        this@MainActivity,
                        "Geliştirici seçenekleri açık değil.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        rootLayout.addView(devBtn)

        scrollView.addView(rootLayout)
        setContentView(scrollView)

        // Açılışta Root kontrolü yap
        refreshRootStatus()
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdownNow()
    }

    private fun refreshRootStatus() {
        isRootAvailable = null
        updateStatusCard()
        executor.execute {
            val rooted = checkRootAccess()
            runOnUiThread {
                isRootAvailable = rooted
                updateStatusCard()
            }
        }
    }

    private fun updateStatusCard() {
        when (isRootAvailable) {
            true -> {
                statusCard.background = roundedBg(Color.parseColor("#D0BCFF"), 12)
                statusTitle.text = "Mod: Rootlu (Tam Yetki)"
                statusSubtitle.text = "Komutlar doğrudan su kabuğu üzerinden çalıştırılır."
            }
            false -> {
                statusCard.background = roundedBg(Color.parseColor("#E8DEF8"), 12)
                statusTitle.text = "Mod: Rootsuz (Yardımcı Mod)"
                statusSubtitle.text = "Doğrudan reboot engelli. Tuş kombinasyonu ve ADB komutları gösterilir."
            }
            null -> {
                statusCard.background = roundedBg(Color.parseColor("#E0E0E0"), 12)
                statusTitle.text = "Root yetkisi kontrol ediliyor..."
                statusSubtitle.text = ""
            }
        }
    }

    private fun showRootConfirmDialog(target: RebootTarget) {
        AlertDialog.Builder(this)
            .setTitle(target.title)
            .setMessage("Cihaz şimdi '${target.title}' modunda yeniden başlatılsın mı?")
            .setPositiveButton("Evet, Başlat") { _, _ ->
                executor.execute {
                    val success = executeRootCommand(target.rootCommand)
                    if (!success) {
                        runOnUiThread {
                            Toast.makeText(
                                this@MainActivity,
                                "Komut çalıştırılamadı veya Root reddedildi.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun showNonRootDialog(target: RebootTarget) {
        val message = buildString {
            append("Android güvenlik kısıtlamaları nedeniyle rootsuz uygulamalar doğrudan sistem moduna geçemez. Şu iki yöntemden birini kullanabilirsiniz:\n\n")
            append("1. PC / LADB Komutu:\n${target.adbCommand}\n\n")
            append("2. Donanım Tuşları:\n${target.manualHint}")
        }

        AlertDialog.Builder(this)
            .setTitle("${target.title} (Rootsuz)")
            .setMessage(message)
            .setPositiveButton("Tamam", null)
            .show()
    }

    private fun checkRootAccess(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            process.waitFor() == 0
        } catch (e: Exception) {
            false
        }
    }

    private fun executeRootCommand(command: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            process.waitFor() == 0
        } catch (e: Exception) {
            false
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun roundedBg(color: Int, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    private fun outlinedBg(strokeColor: Int, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke(dp(1), strokeColor)
            cornerRadius = dp(radiusDp).toFloat()
        }
    }
}

enum class RebootTarget(
    val title: String,
    val rootCommand: String,
    val adbCommand: String,
    val manualHint: String
) {
    NORMAL(
        title = "Normal Yeniden Başlat",
        rootCommand = "svc power reboot 2>/dev/null || reboot",
        adbCommand = "adb reboot",
        manualHint = "Güç tuşuna basılı tutup 'Yeniden Başlat' seçeneğine dokunun."
    ),
    RECOVERY(
        title = "Recovery Modu",
        rootCommand = "svc power reboot recovery 2>/dev/null || reboot recovery",
        adbCommand = "adb reboot recovery",
        manualHint = "Cihazı kapatın. Genellikle 'Güç + Ses Açma' tuşlarına logo gelene kadar basılı tutun."
    ),
    BOOTLOADER(
        title = "Bootloader / Fastboot",
        rootCommand = "svc power reboot bootloader 2>/dev/null || reboot bootloader",
        adbCommand = "adb reboot bootloader",
        manualHint = "Cihazı kapatın. Genellikle 'Güç + Ses Kısma' tuşlarına Fastboot ekranı gelene kadar basılı tutun."
    ),
    FASTBOOTD(
        title = "Fastbootd (Userspace)",
        rootCommand = "svc power reboot fastboot 2>/dev/null || reboot fastboot",
        adbCommand = "adb reboot fastboot",
        manualHint = "Rootsuz cihazlarda doğrudan tuşla girilemez; PC üzerinden 'adb reboot fastboot' komutu gerekir."
    ),
    DOWNLOAD(
        title = "Download Modu (Samsung / Odin)",
        rootCommand = "svc power reboot download 2>/dev/null || reboot download",
        adbCommand = "adb reboot download",
        manualHint = "Cihazı kapatın. Ses Açma + Ses Kısma tuşlarına basılı tutarken USB kablosunu bilgisayara takın."
    ),
    SAFE_MODE(
        title = "Güvenli Mod (Safe Mode)",
        rootCommand = "setprop persist.sys.safemode 1 && (svc power reboot 2>/dev/null || reboot)",
        adbCommand = "adb shell su -c 'setprop persist.sys.safemode 1 && reboot'",
        manualHint = "Güç menüsünü açın, ekrandaki 'Kapat' veya 'Yeniden Başlat' butonuna birkaç saniye basılı tutun."
    ),
    SHUTDOWN(
        title = "Cihazı Kapat",
        rootCommand = "svc power shutdown 2>/dev/null || reboot -p",
        adbCommand = "adb shell reboot -p",
        manualHint = "Güç menüsünden 'Kapat' seçeneğini kullanın."
    )
}
