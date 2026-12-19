package com.ornek.rebootapp

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RebootScreen()
                }
            }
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
        rootCommand = "svc power reboot || reboot",
        adbCommand = "adb reboot",
        manualHint = "Güç tuşuna basılı tutup 'Yeniden Başlat' seçeneğine dokunun."
    ),
    RECOVERY(
        title = "Recovery Modu",
        rootCommand = "svc power reboot recovery || reboot recovery",
        adbCommand = "adb reboot recovery",
        manualHint = "Cihazı kapatın. Genellikle 'Güç + Ses Açma' tuşlarına logo gelene kadar basılı tutun."
    ),
    BOOTLOADER(
        title = "Bootloader / Fastboot",
        rootCommand = "svc power reboot bootloader || reboot bootloader",
        adbCommand = "adb reboot bootloader",
        manualHint = "Cihazı kapatın. Genellikle 'Güç + Ses Kısma' tuşlarına Fastboot ekranı gelene kadar basılı tutun."
    ),
    FASTBOOTD(
        title = "Fastbootd (Userspace)",
        rootCommand = "svc power reboot fastboot || reboot fastboot",
        adbCommand = "adb reboot fastboot",
        manualHint = "Rootsuz cihazlarda doğrudan tuşla girilemez; PC üzerinden 'adb reboot fastboot' komutu gerekir."
    ),
    DOWNLOAD(
        title = "Download Modu (Samsung / Odin)",
        rootCommand = "svc power reboot download || reboot download",
        adbCommand = "adb reboot download",
        manualHint = "Cihazı kapatın. Ses Açma + Ses Kısma tuşlarına basılı tutarken USB kablosunu bilgisayara takın."
    ),
    SAFE_MODE(
        title = "Güvenli Mod (Safe Mode)",
        rootCommand = "setprop persist.sys.safemode 1 && (svc power reboot || reboot)",
        adbCommand = "adb shell su -c 'setprop persist.sys.safemode 1 && reboot'",
        manualHint = "Güç menüsünü açın, ekrandaki 'Kapat' veya 'Yeniden Başlat' butonuna birkaç saniye basılı tutun."
    ),
    SHUTDOWN(
        title = "Cihazı Kapat",
        rootCommand = "svc power shutdown || reboot -p",
        adbCommand = "adb shell reboot -p",
        manualHint = "Güç menüsünden 'Kapat' seçeneğini kullanın."
    )
}

@Composable
fun RebootScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isRootAvailable by remember { mutableStateOf<Boolean?>(null) }
    var selectedNonRootTarget by remember { mutableStateOf<RebootTarget?>(null) }
    var confirmTarget by remember { mutableStateOf<RebootTarget?>(null) }

    // Açılışta Root kontrolü yap
    LaunchedEffect(Unit) {
        isRootAvailable = checkRootAccess()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. ÖNCE SEÇENEK BUTONLARI (ÜSTTE)
        RebootTarget.entries.forEach { target ->
            Button(
                onClick = {
                    if (isRootAvailable == true) {
                        confirmTarget = target
                    } else {
                        selectedNonRootTarget = target
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(text = target.title)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. ALT KISIM: BAŞLIK, DURUM KARTI VE GELİŞTİRİCİ SEÇENEKLERİ
        Text(
            text = "Hızlı Reboot Menüsü",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isRootAvailable == true)
                    MaterialTheme.colorScheme.primaryContainer
                else
                    MaterialTheme.colorScheme.secondaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (isRootAvailable) {
                            true -> "Mod: Rootlu (Tam Yetki)"
                            false -> "Mod: Rootsuz (Yardımcı Mod)"
                            null -> "Root yetkisi kontrol ediliyor..."
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isRootAvailable == true)
                            "Komutlar doğrudan su kabuğu üzerinden çalıştırılır."
                        else
                            "Doğrudan reboot engelli. Tuş kombinasyonu ve ADB komutları gösterilir.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(onClick = {
                    scope.launch { isRootAvailable = checkRootAccess() }
                }) {
                    Text("Yenile")
                }
            }
        }

        // Rootsuz kullanıcılar için Geliştirici Seçenekleri kısayolu (Kablosuz ADB için kullanışlı)
        OutlinedButton(
            onClick = {
                try {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                } catch (e: Exception) {
                    Toast.makeText(context, "Geliştirici seçenekleri açık değil.", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Geliştirici Seçeneklerini Aç (ADB / USB Hata Ayıklama)")
        }
    }

    // Rootlu Onay Diyaloğu
    confirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmTarget = null },
            title = { Text(target.title) },
            text = { Text("Cihaz şimdi '${target.title}' modunda yeniden başlatılsın mı?") },
            confirmButton = {
                Button(onClick = {
                    val cmd = target.rootCommand
                    confirmTarget = null
                    scope.launch {
                        val success = executeRootCommand(cmd)
                        if (!success) {
                            Toast.makeText(context, "Komut çalıştırılamadı veya Root reddedildi.", Toast.LENGTH_LONG).show()
                        }
                    }
                }) {
                    Text("Evet, Başlat")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmTarget = null }) {
                    Text("İptal")
                }
            }
        )
    }

    // Rootsuz Rehber & ADB Diyaloğu
    selectedNonRootTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { selectedNonRootTarget = null },
            title = { Text("${target.title} (Rootsuz)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Android güvenlik kısıtlamaları nedeniyle rootsuz uygulamalar doğrudan sistem moduna geçemez. Şu iki yöntemden birini kullanabilirsiniz:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "1. PC / LADB Komutu:\n${target.adbCommand}",
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "2. Donanım Tuşları:\n${target.manualHint}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedNonRootTarget = null }) {
                    Text("Tamam")
                }
            }
        )
    }
}

// Root yetkisini kontrol eder
suspend fun checkRootAccess(): Boolean = withContext(Dispatchers.IO) {
    try {
        val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
        val exitCode = process.waitFor()
        exitCode == 0
    } catch (e: Exception) {
        false
    }
}

// Root komutunu çalıştırır
suspend fun executeRootCommand(command: String): Boolean = withContext(Dispatchers.IO) {
    try {
        val process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
        process.waitFor() == 0
    } catch (e: Exception) {
        false
    }
}
